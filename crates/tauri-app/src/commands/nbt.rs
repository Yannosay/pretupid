use std::collections::BTreeMap;
use std::io::Read;
use std::path::Path;

const MAX_DEPTH: usize = 64;
const MAX_NBT_BYTES: u64 = 64 * 1024 * 1024;

#[derive(Debug, Clone, PartialEq)]
pub enum Tag {
    Integer(i64),
    Float(f64),
    Text(String),
    List(Vec<Tag>),
    Compound(BTreeMap<String, Tag>),
    Skipped,
}

impl Tag {
    pub fn get(&self, key: &str) -> Option<&Tag> {
        match self {
            Tag::Compound(map) => map.get(key),
            _ => None,
        }
    }

    pub fn integer(&self) -> Option<i64> {
        match self {
            Tag::Integer(value) => Some(*value),
            _ => None,
        }
    }

    pub fn text(&self) -> Option<&str> {
        match self {
            Tag::Text(value) => Some(value),
            _ => None,
        }
    }
}

struct Reader<'a> {
    data: &'a [u8],
    position: usize,
}

impl Reader<'_> {
    fn take(&mut self, count: usize) -> Option<&[u8]> {
        let end = self.position.checked_add(count)?;
        let slice = self.data.get(self.position..end)?;
        self.position = end;
        Some(slice)
    }

    fn byte(&mut self) -> Option<u8> {
        self.take(1).map(|b| b[0])
    }

    fn length(&mut self) -> Option<usize> {
        let raw = i32::from_be_bytes(self.take(4)?.try_into().ok()?);
        usize::try_from(raw).ok()
    }

    fn string(&mut self) -> Option<String> {
        let length = u16::from_be_bytes(self.take(2)?.try_into().ok()?) as usize;
        Some(String::from_utf8_lossy(self.take(length)?).to_string())
    }

    fn payload(&mut self, kind: u8, depth: usize) -> Option<Tag> {
        if depth > MAX_DEPTH {
            return None;
        }
        Some(match kind {
            1 => Tag::Integer(i64::from(self.byte()? as i8)),
            2 => Tag::Integer(i64::from(i16::from_be_bytes(
                self.take(2)?.try_into().ok()?,
            ))),
            3 => Tag::Integer(i64::from(i32::from_be_bytes(
                self.take(4)?.try_into().ok()?,
            ))),
            4 => Tag::Integer(i64::from_be_bytes(self.take(8)?.try_into().ok()?)),
            5 => Tag::Float(f64::from(f32::from_be_bytes(
                self.take(4)?.try_into().ok()?,
            ))),
            6 => Tag::Float(f64::from_be_bytes(self.take(8)?.try_into().ok()?)),
            7 => {
                let length = self.length()?;
                self.take(length)?;
                Tag::Skipped
            }
            8 => Tag::Text(self.string()?),
            9 => {
                let element = self.byte()?;
                let raw = i32::from_be_bytes(self.take(4)?.try_into().ok()?);
                let length = usize::try_from(raw).unwrap_or(0);
                if element == 0 {
                    return Some(Tag::List(Vec::new()));
                }
                let mut items = Vec::new();
                for _ in 0..length {
                    items.push(self.payload(element, depth + 1)?);
                }
                Tag::List(items)
            }
            10 => {
                let mut map = BTreeMap::new();
                loop {
                    let kind = self.byte()?;
                    if kind == 0 {
                        break;
                    }
                    let name = self.string()?;
                    map.insert(name, self.payload(kind, depth + 1)?);
                }
                Tag::Compound(map)
            }
            11 => {
                let length = self.length()?;
                self.take(length.checked_mul(4)?)?;
                Tag::Skipped
            }
            12 => {
                let length = self.length()?;
                self.take(length.checked_mul(8)?)?;
                Tag::Skipped
            }
            _ => return None,
        })
    }
}

pub fn parse(data: &[u8]) -> Option<Tag> {
    let mut reader = Reader { data, position: 0 };
    if reader.byte()? != 10 {
        return None;
    }
    reader.string()?;
    reader.payload(10, 0)
}

pub fn read_file(path: &Path) -> Option<Tag> {
    let raw = std::fs::read(path).ok()?;
    if raw.starts_with(&[0x1f, 0x8b]) {
        let mut data = Vec::new();
        flate2::read::GzDecoder::new(raw.as_slice())
            .take(MAX_NBT_BYTES)
            .read_to_end(&mut data)
            .ok()?;
        parse(&data)
    } else {
        parse(&raw)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_nested_values_and_skips_arrays() {
        let mut data = vec![10, 0, 0, 10, 0, 4];
        data.extend(b"Data");
        data.extend([7, 0, 1, b'a', 0, 0, 0, 2, 9, 9]);
        data.extend([8, 0, 9]);
        data.extend(b"LevelName");
        data.extend([0, 5]);
        data.extend(b"World");
        data.extend([0, 0]);
        let tag = parse(&data).unwrap();
        let name = tag.get("Data").and_then(|d| d.get("LevelName"));
        assert_eq!(name.and_then(Tag::text), Some("World"));
    }

    #[test]
    fn broken_data_is_rejected_without_panicking() {
        assert!(parse(&[]).is_none());
        assert!(parse(&[10, 0, 0, 7, 0, 0, 255, 255, 255, 255]).is_none());
        assert!(parse(&[10, 0, 0, 11, 0, 0, 127, 255, 255, 255]).is_none());
        assert!(parse(&[10, 0, 0, 8, 0, 0, 255, 255]).is_none());
    }
}
