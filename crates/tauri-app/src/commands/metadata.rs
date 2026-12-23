use std::collections::HashSet;
use std::io::{Cursor, Read, Seek};
use std::path::Path;

const MAX_METADATA_BYTES: u64 = 4 * 1024 * 1024;
const MAX_NESTED_BYTES: u64 = 64 * 1024 * 1024;
const MAX_NESTING: usize = 4;

#[derive(Debug, Clone, Default, PartialEq)]
pub struct ModMetadata {
    pub id: String,
    pub name: String,
    pub loaders: Vec<&'static str>,
    pub provides: HashSet<String>,
    pub requires: HashSet<String>,
    pub conflicts: HashSet<String>,
}

const PLATFORM_IDS: &[&str] = &[
    "minecraft",
    "java",
    "fabricloader",
    "fabric-loader",
    "quilt_loader",
    "forge",
    "neoforge",
    "fml",
    "mixinextras",
];

fn read_entry<R: Read + Seek>(archive: &mut zip::ZipArchive<R>, name: &str) -> Option<Vec<u8>> {
    let entry = archive.by_name(name).ok()?;
    let mut data = Vec::new();
    entry.take(MAX_METADATA_BYTES).read_to_end(&mut data).ok()?;
    Some(data)
}

fn escape_raw_newlines(text: &str) -> String {
    let mut out = String::with_capacity(text.len());
    let mut in_string = false;
    let mut escaped = false;
    for c in text.chars() {
        match c {
            '\n' if in_string => out.push_str("\\n"),
            '\r' | '\t' if in_string => out.push(' '),
            _ => out.push(c),
        }
        if in_string && c == '\\' && !escaped {
            escaped = true;
            continue;
        }
        if c == '"' && !escaped {
            in_string = !in_string;
        }
        escaped = false;
    }
    out
}

fn parse_json(data: &[u8]) -> Option<serde_json::Value> {
    let text = String::from_utf8_lossy(data);
    let text = text.trim_start_matches('\u{feff}');
    serde_json::from_str(text)
        .or_else(|_| serde_json::from_str(&escape_raw_newlines(text)))
        .ok()
}

fn dependency_ids(value: Option<&serde_json::Value>) -> HashSet<String> {
    match value {
        Some(serde_json::Value::Object(map)) => map.keys().cloned().collect(),
        Some(serde_json::Value::Array(items)) => items
            .iter()
            .filter(|item| item.get("optional").and_then(serde_json::Value::as_bool) != Some(true))
            .filter_map(|item| {
                item.as_str()
                    .or_else(|| item.get("id").and_then(serde_json::Value::as_str))
            })
            .map(|id| id.rsplit(':').next().unwrap_or(id).to_string())
            .collect(),
        _ => HashSet::new(),
    }
}

fn fabric(value: &serde_json::Value) -> Option<(ModMetadata, Vec<String>)> {
    let id = value.get("id")?.as_str()?.to_string();
    let provides = value
        .get("provides")
        .and_then(serde_json::Value::as_array)
        .map(|items| {
            items
                .iter()
                .filter_map(|v| v.as_str().map(String::from))
                .collect()
        })
        .unwrap_or_default();
    let nested = value
        .get("jars")
        .and_then(serde_json::Value::as_array)
        .map(|jars| {
            jars.iter()
                .filter_map(|jar| jar.get("file").and_then(serde_json::Value::as_str))
                .map(String::from)
                .collect()
        })
        .unwrap_or_default();
    Some((
        ModMetadata {
            name: value
                .get("name")
                .and_then(serde_json::Value::as_str)
                .unwrap_or(&id)
                .to_string(),
            id,
            loaders: vec!["fabric", "quilt"],
            provides,
            requires: dependency_ids(value.get("depends")),
            conflicts: HashSet::new(),
        },
        nested,
    ))
}

fn quilt(value: &serde_json::Value) -> Option<(ModMetadata, Vec<String>)> {
    let loader = value.get("quilt_loader")?;
    let id = loader.get("id")?.as_str()?.to_string();
    let nested = loader
        .get("jars")
        .and_then(serde_json::Value::as_array)
        .map(|jars| {
            jars.iter()
                .filter_map(|j| j.as_str().map(String::from))
                .collect()
        })
        .unwrap_or_default();
    Some((
        ModMetadata {
            name: loader
                .pointer("/metadata/name")
                .and_then(serde_json::Value::as_str)
                .unwrap_or(&id)
                .to_string(),
            id,
            loaders: vec!["quilt"],
            provides: dependency_ids(loader.get("provides")),
            requires: dependency_ids(loader.get("depends")),
            conflicts: HashSet::new(),
        },
        nested,
    ))
}

fn forge(data: &[u8], loader: &'static str) -> Vec<ModMetadata> {
    let text = String::from_utf8_lossy(data);
    let table: toml::Table = match text.trim_start_matches('\u{feff}').parse() {
        Ok(table) => table,
        Err(_) => return Vec::new(),
    };
    let mods = table.get("mods").and_then(toml::Value::as_array);
    mods.into_iter()
        .flatten()
        .filter_map(|entry| {
            let id = entry.get("modId")?.as_str()?.to_string();
            let mut metadata = ModMetadata {
                name: entry
                    .get("displayName")
                    .and_then(toml::Value::as_str)
                    .unwrap_or(&id)
                    .to_string(),
                loaders: vec![loader],
                ..Default::default()
            };
            let dependencies = table
                .get("dependencies")
                .and_then(|d| d.get(&id))
                .and_then(toml::Value::as_array);
            for dependency in dependencies.into_iter().flatten() {
                let target = match dependency.get("modId").and_then(toml::Value::as_str) {
                    Some(target) => target.to_string(),
                    None => continue,
                };
                let side = dependency
                    .get("side")
                    .and_then(toml::Value::as_str)
                    .unwrap_or("BOTH");
                if side.eq_ignore_ascii_case("server") {
                    continue;
                }
                match dependency.get("type").and_then(toml::Value::as_str) {
                    Some(kind) if kind.eq_ignore_ascii_case("required") => {
                        metadata.requires.insert(target);
                    }
                    Some(kind) if kind.eq_ignore_ascii_case("incompatible") => {
                        metadata.conflicts.insert(target);
                    }
                    Some(_) => {}
                    None => {
                        if dependency
                            .get("mandatory")
                            .and_then(toml::Value::as_bool)
                            .unwrap_or(false)
                        {
                            metadata.requires.insert(target);
                        }
                    }
                }
            }
            metadata.id = id;
            Some(metadata)
        })
        .collect()
}

fn breaks_everywhere(value: Option<&serde_json::Value>) -> HashSet<String> {
    match value {
        Some(serde_json::Value::Object(map)) => map
            .iter()
            .filter(|(_, range)| range.as_str() == Some("*"))
            .map(|(id, _)| id.clone())
            .collect(),
        _ => HashSet::new(),
    }
}

fn read_archive<R: Read + Seek>(reader: R, depth: usize) -> Option<Vec<ModMetadata>> {
    let mut archive = zip::ZipArchive::new(reader).ok()?;
    let mut found: Vec<ModMetadata> = Vec::new();
    let mut nested: Vec<String> = Vec::new();

    let quilt_json = read_entry(&mut archive, "quilt.mod.json").and_then(|d| parse_json(&d));
    let fabric_json = read_entry(&mut archive, "fabric.mod.json").and_then(|d| parse_json(&d));
    if let Some((mut metadata, jars)) = fabric_json.as_ref().and_then(fabric) {
        metadata.conflicts =
            breaks_everywhere(fabric_json.as_ref().and_then(|value| value.get("breaks")));
        found.push(metadata);
        nested.extend(jars);
    } else if let Some((metadata, jars)) = quilt_json.as_ref().and_then(quilt) {
        found.push(metadata);
        nested.extend(jars);
    }
    for (name, loader) in [
        ("META-INF/neoforge.mods.toml", "neoforge"),
        ("META-INF/mods.toml", "forge"),
    ] {
        if let Some(data) = read_entry(&mut archive, name) {
            for metadata in forge(&data, loader) {
                match found.iter_mut().find(|m| m.id == metadata.id) {
                    Some(existing) => existing.loaders.extend(metadata.loaders),
                    None => found.push(metadata),
                }
            }
        }
    }
    if let Some(index) =
        read_entry(&mut archive, "META-INF/jarjar/metadata.json").and_then(|d| parse_json(&d))
    {
        if let Some(jars) = index.get("jars").and_then(serde_json::Value::as_array) {
            nested.extend(
                jars.iter()
                    .filter_map(|jar| jar.get("path").and_then(serde_json::Value::as_str))
                    .map(String::from),
            );
        }
    }

    if depth < MAX_NESTING && !found.is_empty() {
        let mut bundled = HashSet::new();
        for name in nested {
            let entry = match archive.by_name(&name) {
                Ok(entry) if entry.size() <= MAX_NESTED_BYTES => entry,
                _ => continue,
            };
            let mut data = Vec::new();
            if entry.take(MAX_NESTED_BYTES).read_to_end(&mut data).is_err() {
                continue;
            }
            for inner in read_archive(Cursor::new(data), depth + 1).unwrap_or_default() {
                bundled.insert(inner.id);
                bundled.extend(inner.provides);
            }
        }
        found[0].provides.extend(bundled);
    }
    Some(found)
}

pub fn read_jar(path: &Path) -> Option<Vec<ModMetadata>> {
    let file = std::fs::File::open(path).ok()?;
    read_archive(std::io::BufReader::new(file), 0)
}

pub fn is_platform_id(id: &str) -> bool {
    PLATFORM_IDS.contains(&id)
}

#[cfg(test)]
pub mod tests {
    use super::*;
    use std::io::Write;

    pub fn jar(entries: &[(&str, &[u8])]) -> Vec<u8> {
        let mut writer = zip::ZipWriter::new(Cursor::new(Vec::new()));
        for (name, data) in entries {
            writer
                .start_file(*name, zip::write::SimpleFileOptions::default())
                .unwrap();
            writer.write_all(data).unwrap();
        }
        writer.finish().unwrap().into_inner()
    }

    #[test]
    fn fabric_mods_expose_bundled_modules() {
        let inner = jar(&[("fabric.mod.json", br#"{"id":"inner","provides":["alias"]}"#)]);
        let outer = jar(&[
            (
                "fabric.mod.json",
                br#"{"id":"outer","depends":{"fabric-api":"*","minecraft":">=1.21"},"breaks":{"optifine":"*","sodium":"<0.5"},"jars":[{"file":"META-INF/jars/inner.jar"}]}"#,
            ),
            ("META-INF/jars/inner.jar", &inner),
        ]);
        let found = read_archive(Cursor::new(outer), 0).unwrap();
        assert_eq!(found[0].id, "outer");
        assert!(found[0].requires.contains("fabric-api"));
        assert!(found[0].provides.contains("inner"));
        assert!(found[0].provides.contains("alias"));
        assert!(found[0].conflicts.contains("optifine"));
        assert!(!found[0].conflicts.contains("sodium"));
    }

    #[test]
    fn forge_dependencies_respect_type_and_side() {
        let toml = br#"
modLoader="javafml"
[[mods]]
modId="create"
displayName="Create"
[[dependencies.create]]
modId="flywheel"
type="required"
side="CLIENT"
[[dependencies.create]]
modId="jei"
mandatory=false
[[dependencies.create]]
modId="serveronly"
mandatory=true
side="SERVER"
[[dependencies.create]]
modId="rubidium"
type="incompatible"
"#;
        let found = read_archive(
            Cursor::new(jar(&[("META-INF/neoforge.mods.toml", toml)])),
            0,
        )
        .unwrap();
        assert_eq!(found[0].loaders, vec!["neoforge"]);
        assert_eq!(found[0].requires, HashSet::from(["flywheel".to_string()]));
        assert_eq!(found[0].conflicts, HashSet::from(["rubidium".to_string()]));
    }

    #[test]
    fn raw_newlines_in_descriptions_are_tolerated() {
        let data = jar(&[(
            "fabric.mod.json",
            b"{\"id\":\"messy\",\"description\":\"line one\nline \\\"two\\\"\"}",
        )]);
        assert_eq!(read_archive(Cursor::new(data), 0).unwrap()[0].id, "messy");
    }
}
