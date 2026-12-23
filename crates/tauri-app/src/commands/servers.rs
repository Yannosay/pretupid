use std::time::{Duration, Instant};

use hickory_resolver::proto::rr::RData;
use hickory_resolver::TokioResolver;
use serde::Serialize;
use tokio::io::{AsyncRead, AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpStream;

const DEFAULT_PORT: u16 = 25565;
const TIMEOUT: Duration = Duration::from_secs(6);
const MAX_RESPONSE_BYTES: usize = 2 * 1024 * 1024;
const MAX_ICON_BYTES: usize = 256 * 1024;

#[derive(Debug, Serialize, Default, PartialEq)]
pub struct ServerStatus {
    pub online: bool,
    pub players: i64,
    pub max_players: i64,
    pub version: String,
    pub motd: String,
    pub latency_ms: u64,
    pub icon: Option<String>,
}

pub fn parse_address(address: &str) -> Option<(String, Option<u16>)> {
    let address = address.trim();
    if address.is_empty()
        || address.len() > 255
        || !address
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || ".-:_[]".contains(c))
    {
        return None;
    }
    if let Some(rest) = address.strip_prefix('[') {
        let (host, tail) = rest.split_once(']')?;
        let port = match tail.strip_prefix(':') {
            Some(port) => Some(port.parse().ok()?),
            None if tail.is_empty() => None,
            None => return None,
        };
        return Some((host.to_string(), port));
    }
    match address.matches(':').count() {
        0 => Some((address.to_string(), None)),
        1 => {
            let (host, port) = address.split_once(':')?;
            (!host.is_empty()).then_some(())?;
            Some((host.to_string(), Some(port.parse().ok()?)))
        }
        _ => Some((address.to_string(), None)),
    }
}

fn write_varint(out: &mut Vec<u8>, mut value: u32) {
    loop {
        let byte = (value & 0x7f) as u8;
        value >>= 7;
        if value == 0 {
            out.push(byte);
            return;
        }
        out.push(byte | 0x80);
    }
}

async fn read_varint(stream: &mut (impl AsyncRead + Unpin)) -> Result<u32, String> {
    let mut value = 0u32;
    for shift in (0..35).step_by(7) {
        let byte = stream.read_u8().await.map_err(|e| e.to_string())?;
        value |= u32::from(byte & 0x7f)
            .checked_shl(shift)
            .unwrap_or_default();
        if byte & 0x80 == 0 {
            return Ok(value);
        }
    }
    Err("invalid response".to_string())
}

fn packet(id: u32, body: &[u8]) -> Vec<u8> {
    let mut payload = Vec::new();
    write_varint(&mut payload, id);
    payload.extend_from_slice(body);
    let mut out = Vec::new();
    write_varint(&mut out, payload.len() as u32);
    out.extend(payload);
    out
}

fn handshake(host: &str, port: u16) -> Vec<u8> {
    let mut body = Vec::new();
    write_varint(&mut body, u32::MAX);
    write_varint(&mut body, host.len() as u32);
    body.extend_from_slice(host.as_bytes());
    body.extend_from_slice(&port.to_be_bytes());
    write_varint(&mut body, 1);
    let mut out = packet(0, &body);
    out.extend(packet(0, &[]));
    out
}

fn plain_text(value: &serde_json::Value, depth: usize) -> String {
    if depth > 16 {
        return String::new();
    }
    match value {
        serde_json::Value::String(text) => text.clone(),
        serde_json::Value::Array(items) => items.iter().map(|i| plain_text(i, depth + 1)).collect(),
        serde_json::Value::Object(map) => {
            let mut text = map
                .get("text")
                .or_else(|| map.get("translate"))
                .and_then(serde_json::Value::as_str)
                .unwrap_or_default()
                .to_string();
            if let Some(extra) = map.get("extra") {
                text.push_str(&plain_text(extra, depth + 1));
            }
            text
        }
        _ => String::new(),
    }
}

fn strip_formatting(text: &str) -> String {
    let mut out = String::with_capacity(text.len());
    let mut chars = text.chars();
    while let Some(c) = chars.next() {
        if c == '\u{a7}' {
            chars.next();
        } else {
            out.push(c);
        }
    }
    out.lines()
        .map(|line| line.split_whitespace().collect::<Vec<_>>().join(" "))
        .filter(|line| !line.is_empty())
        .collect::<Vec<_>>()
        .join("\n")
        .chars()
        .take(400)
        .collect()
}

fn read_status(json: &str, latency_ms: u64) -> Result<ServerStatus, String> {
    let value: serde_json::Value = serde_json::from_str(json).map_err(|e| e.to_string())?;
    let number = |pointer: &str| {
        value
            .pointer(pointer)
            .and_then(serde_json::Value::as_i64)
            .unwrap_or_default()
    };
    Ok(ServerStatus {
        online: true,
        players: number("/players/online"),
        max_players: number("/players/max"),
        version: strip_formatting(
            value
                .pointer("/version/name")
                .and_then(serde_json::Value::as_str)
                .unwrap_or_default(),
        ),
        motd: value
            .get("description")
            .map(|d| strip_formatting(&plain_text(d, 0)))
            .unwrap_or_default(),
        latency_ms,
        icon: value
            .get("favicon")
            .and_then(serde_json::Value::as_str)
            .map(|icon| icon.replace(['\n', '\r'], ""))
            .filter(|icon| {
                icon.starts_with("data:image/png;base64,") && icon.len() <= MAX_ICON_BYTES
            }),
    })
}

async fn resolve(host: &str) -> Option<(String, u16)> {
    let resolver = TokioResolver::builder_tokio().ok()?.build().ok()?;
    let answer = resolver
        .srv_lookup(format!("_minecraft._tcp.{host}."))
        .await
        .ok()?;
    answer
        .answers()
        .iter()
        .filter_map(|record| match &record.data {
            RData::SRV(srv) => Some(srv),
            _ => None,
        })
        .min_by_key(|srv| srv.priority)
        .map(|srv| {
            (
                srv.target.to_utf8().trim_end_matches('.').to_string(),
                srv.port,
            )
        })
}

async fn query(host: String, port: Option<u16>) -> Result<ServerStatus, String> {
    let is_ip = host.parse::<std::net::IpAddr>().is_ok();
    let (target, port) = match port {
        Some(port) => (host.clone(), port),
        None if is_ip => (host.clone(), DEFAULT_PORT),
        None => tokio::time::timeout(Duration::from_secs(2), resolve(&host))
            .await
            .ok()
            .flatten()
            .unwrap_or((host.clone(), DEFAULT_PORT)),
    };
    let started = Instant::now();
    let mut stream = TcpStream::connect((target.as_str(), port))
        .await
        .map_err(|e| e.to_string())?;
    let latency_ms = started.elapsed().as_millis() as u64;
    stream.set_nodelay(true).ok();
    stream
        .write_all(&handshake(&host, port))
        .await
        .map_err(|e| e.to_string())?;
    read_varint(&mut stream).await?;
    if read_varint(&mut stream).await? != 0 {
        return Err("invalid response".to_string());
    }
    let length = read_varint(&mut stream).await? as usize;
    if length > MAX_RESPONSE_BYTES {
        return Err("invalid response".to_string());
    }
    let mut data = vec![0u8; length];
    stream
        .read_exact(&mut data)
        .await
        .map_err(|e| e.to_string())?;
    read_status(&String::from_utf8_lossy(&data), latency_ms)
}

#[tauri::command]
pub async fn ping_server(address: String) -> Result<ServerStatus, String> {
    let (host, port) =
        parse_address(&address).ok_or_else(|| "That is not a valid server address.".to_string())?;
    match tokio::time::timeout(TIMEOUT, query(host, port)).await {
        Ok(Ok(status)) => Ok(status),
        _ => Ok(ServerStatus::default()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn addresses() {
        assert_eq!(
            parse_address(" mc.example.net "),
            Some(("mc.example.net".to_string(), None))
        );
        assert_eq!(
            parse_address("mc.example.net:25570"),
            Some(("mc.example.net".to_string(), Some(25570)))
        );
        assert_eq!(
            parse_address("[::1]:25566"),
            Some(("::1".to_string(), Some(25566)))
        );
        assert_eq!(parse_address("::1"), Some(("::1".to_string(), None)));
        for bad in [
            "",
            ":25565",
            "a b",
            "host:99999",
            "host:",
            "http://x/y",
            "[::1",
        ] {
            assert_eq!(parse_address(bad), None, "{bad}");
        }
    }

    #[test]
    fn status_text_is_flattened_and_cleaned() {
        let status = read_status(
            r#"{"version":{"name":"§aPaper 26.3"},"players":{"online":3,"max":20},"description":{"text":"§lHello","extra":[{"text":"   world"},"\n§7line two"]},"favicon":"javascript:alert(1)"}"#,
            12,
        )
        .unwrap();
        assert_eq!(status.version, "Paper 26.3");
        assert_eq!(status.motd, "Hello world\nline two");
        assert_eq!((status.players, status.max_players), (3, 20));
        assert_eq!(status.icon, None);
    }

    #[tokio::test]
    async fn pings_a_local_server_and_survives_a_broken_one() {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let port = listener.local_addr().unwrap().port();
        tokio::spawn(async move {
            let (mut socket, _) = listener.accept().await.unwrap();
            let mut buffer = [0u8; 256];
            let _ = socket.read(&mut buffer).await.unwrap();
            let json = br#"{"players":{"online":1,"max":2},"description":"Hi"}"#;
            let mut body = Vec::new();
            write_varint(&mut body, json.len() as u32);
            body.extend_from_slice(json);
            socket.write_all(&packet(0, &body)).await.unwrap();
            let (mut socket, _) = listener.accept().await.unwrap();
            let _ = socket.read(&mut buffer).await.unwrap();
            socket.write_all(&[0xff; 32]).await.unwrap();
        });
        let status = ping_server(format!("127.0.0.1:{port}")).await.unwrap();
        assert!(status.online);
        assert_eq!(status.motd, "Hi");
        let broken = ping_server(format!("127.0.0.1:{port}")).await.unwrap();
        assert!(!broken.online);
    }
}
