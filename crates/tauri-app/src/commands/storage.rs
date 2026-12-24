use std::path::Path;

use serde::Serialize;
use tauri::State;

use super::content::{ensure_idle, load_instance};
use super::util::dir_size;
use crate::state::AppState;

const LOG_FOLDERS: [&str; 2] = ["logs", "crash-reports"];
const FOLDERS: [(&str, &[&str]); 6] = [
    ("Worlds", &["saves"]),
    ("Mods", &["mods"]),
    ("Resource packs", &["resourcepacks"]),
    ("Shaders", &["shaderpacks"]),
    ("Screenshots", &["screenshots"]),
    ("Logs", &LOG_FOLDERS),
];

#[derive(Debug, Serialize, PartialEq, Eq)]
pub struct StorageEntry {
    pub label: &'static str,
    pub size_bytes: u64,
}

fn measure(root: &Path) -> Vec<StorageEntry> {
    let mut entries: Vec<StorageEntry> = FOLDERS
        .iter()
        .map(|(label, folders)| StorageEntry {
            label,
            size_bytes: folders.iter().map(|name| dir_size(&root.join(name))).sum(),
        })
        .collect();
    let known: u64 = entries.iter().map(|entry| entry.size_bytes).sum();
    entries.push(StorageEntry {
        label: "Other",
        size_bytes: dir_size(root).saturating_sub(known),
    });
    entries.retain(|entry| entry.size_bytes > 0);
    entries.sort_by_key(|entry| std::cmp::Reverse(entry.size_bytes));
    entries
}

fn clear_logs(root: &Path) -> Result<(), String> {
    for folder in LOG_FOLDERS {
        let path = root.join(folder);
        let is_folder = std::fs::symlink_metadata(&path)
            .map(|m| m.is_dir())
            .unwrap_or(false);
        if is_folder {
            std::fs::remove_dir_all(&path)
                .map_err(|e| format!("Could not delete {folder}: {e}"))?;
        }
    }
    Ok(())
}

#[tauri::command]
pub async fn get_instance_storage(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<Vec<StorageEntry>, String> {
    let instance = load_instance(&state, &instance_id).await?;
    let root = state.profiles_dir.join(&instance.folder_name);
    tokio::task::spawn_blocking(move || measure(&root))
        .await
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn clear_instance_logs(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<Vec<StorageEntry>, String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    let root = state.profiles_dir.join(&instance.folder_name);
    tokio::task::spawn_blocking(move || clear_logs(&root).map(|()| measure(&root)))
        .await
        .map_err(|e| e.to_string())?
}

#[cfg(test)]
mod tests {
    use super::*;

    fn write(root: &Path, path: &str, size: usize) {
        let file = root.join(path);
        std::fs::create_dir_all(file.parent().unwrap()).unwrap();
        std::fs::write(file, vec![0u8; size]).unwrap();
    }

    #[test]
    fn measures_folders_and_clears_only_logs() {
        let root = tempfile::tempdir().unwrap();
        write(root.path(), "saves/world/level.dat", 500);
        write(root.path(), "logs/latest.log", 40);
        write(root.path(), "crash-reports/crash.txt", 60);
        write(root.path(), "options.txt", 7);
        let labels = |entries: Vec<StorageEntry>| -> Vec<(&str, u64)> {
            entries.iter().map(|e| (e.label, e.size_bytes)).collect()
        };
        assert_eq!(
            labels(measure(root.path())),
            [("Worlds", 500), ("Logs", 100), ("Other", 7)]
        );
        clear_logs(root.path()).unwrap();
        clear_logs(root.path()).unwrap();
        assert_eq!(
            labels(measure(root.path())),
            [("Worlds", 500), ("Other", 7)]
        );
    }

    #[test]
    fn a_missing_instance_folder_uses_no_space() {
        let root = tempfile::tempdir().unwrap();
        assert!(measure(&root.path().join("missing")).is_empty());
    }
}
