use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::time::SystemTime;

use pretupid_core::instance::{is_safe_file_name, Instance};
use serde::Serialize;
use tauri::State;

use super::content::{ensure_idle, load_instance};
use super::{nbt, util};
use crate::state::AppState;

const MAX_WORLD_BYTES: u64 = 64 * 1024 * 1024 * 1024;
const SESSION_LOCK: &str = "session.lock";
const AUTOMATIC_SUFFIX: &str = "-auto";
const AUTOMATIC_KEPT: usize = 5;

#[derive(Debug, Serialize)]
pub struct WorldBackup {
    pub file_name: String,
    pub world: String,
    pub created_at: String,
    pub size_bytes: u64,
    pub automatic: bool,
}

#[derive(Debug, Serialize)]
pub struct World {
    pub folder: String,
    pub name: String,
    pub game_mode: &'static str,
    pub hardcore: bool,
    pub version: Option<String>,
    pub last_played: Option<String>,
    pub size_bytes: u64,
}

#[derive(Debug, Serialize)]
pub struct WorldOverview {
    pub worlds: Vec<World>,
    pub backups: Vec<WorldBackup>,
}

fn saves_dir(state: &AppState, instance: &Instance) -> PathBuf {
    state.profiles_dir.join(&instance.folder_name).join("saves")
}

fn backups_dir(state: &AppState, instance: &Instance) -> PathBuf {
    state.data_dir("backups").join(instance.id.to_string())
}

fn dir_size(path: &Path) -> u64 {
    let entries = match std::fs::read_dir(path) {
        Ok(entries) => entries,
        Err(_) => return 0,
    };
    entries
        .flatten()
        .map(|entry| match entry.file_type() {
            Ok(kind) if kind.is_dir() => dir_size(&entry.path()),
            Ok(kind) if kind.is_file() => entry.metadata().map(|m| m.len()).unwrap_or(0),
            _ => 0,
        })
        .sum()
}

fn timestamp(time: SystemTime) -> String {
    chrono::DateTime::<chrono::Utc>::from(time).to_rfc3339()
}

fn read_world(path: &Path) -> Option<World> {
    let folder = path.file_name()?.to_string_lossy().to_string();
    let level = path.join("level.dat");
    if !level.is_file() {
        return None;
    }
    let tag = nbt::read_file(&level);
    let data = tag.as_ref().and_then(|t| t.get("Data"));
    let integer = |key: &str| data.and_then(|d| d.get(key)).and_then(nbt::Tag::integer);
    Some(World {
        name: data
            .and_then(|d| d.get("LevelName"))
            .and_then(nbt::Tag::text)
            .filter(|name| !name.trim().is_empty())
            .unwrap_or(&folder)
            .to_string(),
        game_mode: match integer("GameType") {
            Some(1) => "Creative",
            Some(2) => "Adventure",
            Some(3) => "Spectator",
            _ => "Survival",
        },
        hardcore: integer("hardcore") == Some(1),
        version: data
            .and_then(|d| d.get("Version"))
            .and_then(|v| v.get("Name"))
            .and_then(nbt::Tag::text)
            .map(String::from),
        last_played: integer("LastPlayed")
            .and_then(chrono::DateTime::from_timestamp_millis)
            .map(|t| t.to_rfc3339()),
        size_bytes: dir_size(path),
        folder,
    })
}

fn read_worlds(saves: &Path) -> Vec<World> {
    let mut worlds: Vec<World> = std::fs::read_dir(saves)
        .map(|entries| {
            entries
                .flatten()
                .filter(|e| e.file_type().map(|t| t.is_dir()).unwrap_or(false))
                .filter_map(|e| read_world(&e.path()))
                .collect()
        })
        .unwrap_or_default();
    worlds.sort_by(|a, b| b.last_played.cmp(&a.last_played));
    worlds
}

fn read_backups(dir: &Path) -> Vec<WorldBackup> {
    let mut backups: Vec<WorldBackup> = std::fs::read_dir(dir)
        .map(|entries| {
            entries
                .flatten()
                .filter_map(|entry| {
                    let file_name = entry.file_name().to_string_lossy().to_string();
                    let stem = file_name.strip_suffix(".zip")?;
                    let automatic = stem.ends_with(AUTOMATIC_SUFFIX);
                    let stem = stem.trim_end_matches(AUTOMATIC_SUFFIX);
                    let world = stem.get(..stem.len().checked_sub(20)?)?.to_string();
                    let meta = entry.metadata().ok()?;
                    Some(WorldBackup {
                        world,
                        automatic,
                        created_at: timestamp(meta.modified().ok()?),
                        size_bytes: meta.len(),
                        file_name,
                    })
                })
                .collect()
        })
        .unwrap_or_default();
    backups.sort_by(|a, b| b.created_at.cmp(&a.created_at));
    backups
}

fn add_folder(
    writer: &mut zip::ZipWriter<std::fs::File>,
    root: &Path,
    dir: &Path,
) -> Result<(), String> {
    let options = zip::write::SimpleFileOptions::default().large_file(true);
    for entry in std::fs::read_dir(dir).map_err(|e| e.to_string())? {
        let entry = entry.map_err(|e| e.to_string())?;
        let kind = entry.file_type().map_err(|e| e.to_string())?;
        let path = entry.path();
        let relative = path
            .strip_prefix(root)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .replace('\\', "/");
        if kind.is_dir() {
            writer
                .add_directory(relative, options)
                .map_err(|e| e.to_string())?;
            add_folder(writer, root, &path)?;
        } else if kind.is_file() && entry.file_name() != SESSION_LOCK {
            let mut file =
                std::fs::File::open(&path).map_err(|e| format!("{}: {e}", path.display()))?;
            let method = match path.extension().and_then(|e| e.to_str()) {
                Some("mca" | "mcc" | "dat" | "dat_old" | "png") => zip::CompressionMethod::Stored,
                _ => zip::CompressionMethod::Deflated,
            };
            writer
                .start_file(relative, options.compression_method(method))
                .map_err(|e| e.to_string())?;
            let mut buffer = vec![0u8; 256 * 1024];
            loop {
                let read = file.read(&mut buffer).map_err(|e| e.to_string())?;
                if read == 0 {
                    break;
                }
                writer
                    .write_all(&buffer[..read])
                    .map_err(|e| e.to_string())?;
            }
        }
    }
    Ok(())
}

fn write_backup(
    world: &Path,
    folder: &str,
    target_dir: &Path,
    automatic: bool,
) -> Result<PathBuf, String> {
    std::fs::create_dir_all(target_dir).map_err(|e| e.to_string())?;
    let stamp = chrono::Local::now().format("%Y-%m-%d_%H-%M-%S");
    let suffix = if automatic { AUTOMATIC_SUFFIX } else { "" };
    let target = target_dir.join(format!("{folder}_{stamp}{suffix}.zip"));
    let partial = target.with_extension("zip.part");
    let result = (|| {
        let file = std::fs::File::create(&partial).map_err(|e| e.to_string())?;
        let mut writer = zip::ZipWriter::new(file);
        add_folder(&mut writer, world, world)?;
        let file = writer.finish().map_err(|e| e.to_string())?;
        file.sync_all().map_err(|e| e.to_string())
    })();
    if let Err(error) = result {
        let _ = std::fs::remove_file(&partial);
        return Err(format!("Could not back up {folder}: {error}"));
    }
    std::fs::rename(&partial, &target).map_err(|e| e.to_string())?;
    Ok(target)
}

fn world_path(saves: &Path, folder: &str) -> Result<PathBuf, String> {
    if !is_safe_file_name(folder) {
        return Err("That world does not exist.".to_string());
    }
    let path = saves.join(folder);
    if path.join("level.dat").is_file() {
        Ok(path)
    } else {
        Err("That world does not exist.".to_string())
    }
}

fn backup_changed_worlds(saves: &Path, target: &Path) -> Vec<String> {
    let mut failures = Vec::new();
    let backups = read_backups(target);
    for world in read_worlds(saves) {
        let changed = std::fs::metadata(saves.join(&world.folder).join("level.dat"))
            .and_then(|m| m.modified())
            .map(timestamp)
            .unwrap_or_default();
        let of_world = |b: &&WorldBackup| b.world == world.folder;
        if backups
            .iter()
            .filter(of_world)
            .any(|b| b.created_at > changed)
        {
            continue;
        }
        match write_backup(&saves.join(&world.folder), &world.folder, target, true) {
            Ok(_) => {
                for old in backups
                    .iter()
                    .filter(of_world)
                    .filter(|b| b.automatic)
                    .skip(AUTOMATIC_KEPT - 1)
                {
                    let _ = std::fs::remove_file(target.join(&old.file_name));
                }
            }
            Err(error) => failures.push(error),
        }
    }
    failures
}

pub async fn backup_before_launch(state: &AppState, instance: &Instance) -> Vec<String> {
    let saves = saves_dir(state, instance);
    let target = backups_dir(state, instance);
    tokio::task::spawn_blocking(move || backup_changed_worlds(&saves, &target))
        .await
        .unwrap_or_else(|e| vec![e.to_string()])
}

#[tauri::command]
pub async fn list_worlds(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<WorldOverview, String> {
    let instance = load_instance(&state, &instance_id).await?;
    let saves = saves_dir(&state, &instance);
    let backups = backups_dir(&state, &instance);
    tokio::task::spawn_blocking(move || WorldOverview {
        worlds: read_worlds(&saves),
        backups: read_backups(&backups),
    })
    .await
    .map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn backup_world(
    state: State<'_, AppState>,
    instance_id: String,
    folder: String,
) -> Result<(), String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    let world = world_path(&saves_dir(&state, &instance), &folder)?;
    let target = backups_dir(&state, &instance);
    tokio::task::spawn_blocking(move || write_backup(&world, &folder, &target, false))
        .await
        .map_err(|e| e.to_string())?
        .map(|_| ())
}

#[tauri::command]
pub async fn restore_world_backup(
    state: State<'_, AppState>,
    instance_id: String,
    file_name: String,
) -> Result<String, String> {
    let instance = load_instance(&state, &instance_id).await?;
    let backups = backups_dir(&state, &instance);
    let known = read_backups(&backups)
        .into_iter()
        .find(|b| b.file_name == file_name)
        .ok_or_else(|| "That backup does not exist.".to_string())?;
    let saves = saves_dir(&state, &instance);
    std::fs::create_dir_all(&saves).map_err(|e| e.to_string())?;
    let target = util::unique_path(&saves, &known.world);
    let source = backups.join(&known.file_name);
    let restored = target.clone();
    tokio::task::spawn_blocking(move || {
        util::extract_zip_safe(&source, &restored, MAX_WORLD_BYTES).inspect_err(|_| {
            let _ = std::fs::remove_dir_all(&restored);
        })
    })
    .await
    .map_err(|e| e.to_string())??;
    Ok(target
        .file_name()
        .map(|n| n.to_string_lossy().to_string())
        .unwrap_or_default())
}

#[tauri::command]
pub async fn delete_world_backup(
    state: State<'_, AppState>,
    instance_id: String,
    file_name: String,
) -> Result<(), String> {
    let instance = load_instance(&state, &instance_id).await?;
    let dir = backups_dir(&state, &instance);
    if !read_backups(&dir).iter().any(|b| b.file_name == file_name) {
        return Err("That backup does not exist.".to_string());
    }
    tokio::fs::remove_file(dir.join(file_name))
        .await
        .map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn world(root: &Path, folder: &str) -> PathBuf {
        let path = root.join(folder);
        std::fs::create_dir_all(path.join("region")).unwrap();
        std::fs::write(path.join("level.dat"), b"broken").unwrap();
        std::fs::write(path.join(SESSION_LOCK), b"lock").unwrap();
        std::fs::write(path.join("region").join("r.0.0.mca"), vec![7u8; 9000]).unwrap();
        path
    }

    #[test]
    fn backups_round_trip_without_the_session_lock() {
        let root = tempfile::tempdir().unwrap();
        let source = world(root.path(), "My_World 2");
        let target = root.path().join("backups");
        write_backup(&source, "My_World 2", &target, false).unwrap();
        let backups = read_backups(&target);
        assert_eq!(backups.len(), 1);
        assert_eq!(backups[0].world, "My_World 2");
        assert!(!backups[0].automatic);
        let restored = root.path().join("restored");
        util::extract_zip_safe(
            &target.join(&backups[0].file_name),
            &restored,
            MAX_WORLD_BYTES,
        )
        .unwrap();
        assert_eq!(
            std::fs::read(restored.join("region").join("r.0.0.mca")).unwrap(),
            vec![7u8; 9000]
        );
        assert!(!restored.join(SESSION_LOCK).exists());
    }

    #[test]
    fn unchanged_worlds_are_not_backed_up_twice() {
        let root = tempfile::tempdir().unwrap();
        let saves = root.path().join("saves");
        world(&saves, "World");
        let target = root.path().join("backups");
        std::thread::sleep(std::time::Duration::from_millis(20));
        assert!(backup_changed_worlds(&saves, &target).is_empty());
        assert!(backup_changed_worlds(&saves, &target).is_empty());
        let backups = read_backups(&target);
        assert_eq!(backups.len(), 1);
        assert!(backups[0].automatic);
    }

    #[test]
    fn worlds_with_unreadable_metadata_are_still_listed() {
        let root = tempfile::tempdir().unwrap();
        world(root.path(), "Old");
        let worlds = read_worlds(root.path());
        assert_eq!(worlds[0].name, "Old");
        assert!(worlds[0].size_bytes >= 9000);
    }
}
