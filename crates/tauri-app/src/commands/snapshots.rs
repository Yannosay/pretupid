use std::collections::{HashMap, HashSet};
use std::path::{Component, Path, PathBuf};

use pretupid_core::instance::{
    is_safe_file_name, Instance, InstanceMod, NewInstanceMod, UpdateInstanceRequest,
};
use serde::{Deserialize, Serialize};
use tauri::State;
use uuid::Uuid;

use super::content::{content_dir, content_file_path, ensure_idle, load_instance, reconcile_disk};
use super::util;
use crate::state::AppState;

const AUTOMATIC_KEPT: usize = 10;
const CONFIG_FOLDER: &str = "config";
const MAX_CONFIG_FILE_BYTES: u64 = 8 * 1024 * 1024;

#[derive(Debug, Clone, Serialize, Deserialize)]
struct SnapshotFile {
    entry: InstanceMod,
    sha1: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
struct ConfigFile {
    path: String,
    sha1: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct Snapshot {
    id: String,
    label: String,
    automatic: bool,
    created_at: String,
    minecraft_version: String,
    mod_loader: String,
    loader_version: Option<String>,
    files: Vec<SnapshotFile>,
    config: Option<Vec<ConfigFile>>,
}

#[derive(Debug, Serialize)]
pub struct SnapshotSummary {
    pub id: String,
    pub label: String,
    pub automatic: bool,
    pub created_at: String,
    pub minecraft_version: String,
    pub mod_loader: String,
    pub added: Vec<String>,
    pub removed: Vec<String>,
    pub changed: Vec<String>,
    pub file_count: usize,
}

struct Store {
    root: PathBuf,
}

impl Store {
    fn open(state: &AppState, instance: &Instance) -> Self {
        Self {
            root: state.data_dir("snapshots").join(instance.id.to_string()),
        }
    }

    fn object(&self, sha1: &str) -> PathBuf {
        self.root.join("objects").join(sha1)
    }

    fn manifest(&self, id: &str) -> PathBuf {
        self.root.join(format!("{id}.json"))
    }

    fn list(&self) -> Vec<Snapshot> {
        let mut snapshots: Vec<Snapshot> = std::fs::read_dir(&self.root)
            .map(|entries| {
                entries
                    .flatten()
                    .filter(|e| e.path().extension().is_some_and(|x| x == "json"))
                    .filter_map(|e| serde_json::from_slice(&std::fs::read(e.path()).ok()?).ok())
                    .collect()
            })
            .unwrap_or_default();
        snapshots.sort_by(|a, b| b.created_at.cmp(&a.created_at));
        snapshots
    }

    fn keep_object(&self, source: &Path, sha1: &str) -> Result<(), String> {
        let target = self.object(sha1);
        if target.exists() {
            return Ok(());
        }
        std::fs::create_dir_all(self.root.join("objects")).map_err(|e| e.to_string())?;
        let partial = target.with_extension(Uuid::new_v4().to_string());
        std::fs::copy(source, &partial).map_err(|e| e.to_string())?;
        std::fs::rename(&partial, &target).map_err(|e| e.to_string())
    }

    fn keep_config(&self, config: &Path) -> Result<Vec<ConfigFile>, String> {
        config_files(config)?
            .into_iter()
            .map(|path| {
                let source = config.join(&path);
                let sha1 = util::sha1_file_blocking(&source)
                    .and_then(|sha1| self.keep_object(&source, &sha1).map(|_| sha1))
                    .map_err(|e| format!("Could not store config/{path}: {e}"))?;
                Ok(ConfigFile { path, sha1 })
            })
            .collect()
    }

    fn restore_config(&self, files: &[ConfigFile], config: &Path) -> Result<(), String> {
        let wanted: HashSet<&str> = files.iter().map(|f| f.path.as_str()).collect();
        for path in config_files(config)? {
            if !wanted.contains(path.as_str()) {
                std::fs::remove_file(config.join(&path))
                    .map_err(|e| format!("Could not remove config/{path}: {e}"))?;
                Path::new(&path)
                    .ancestors()
                    .skip(1)
                    .filter(|folder| !folder.as_os_str().is_empty())
                    .take_while(|folder| std::fs::remove_dir(config.join(folder)).is_ok())
                    .for_each(drop);
            }
        }
        for file in files.iter().filter(|f| is_inside(&f.path)) {
            let target = config.join(&file.path);
            if let Ok(meta) = std::fs::metadata(&target) {
                if meta.is_dir() {
                    let _ = std::fs::remove_dir(&target);
                } else if meta.len() > MAX_CONFIG_FILE_BYTES
                    || util::sha1_file_blocking(&target).is_ok_and(|sha1| sha1 == file.sha1)
                {
                    continue;
                }
            }
            target
                .parent()
                .map_or(Ok(()), std::fs::create_dir_all)
                .and_then(|_| std::fs::copy(self.object(&file.sha1), &target))
                .map_err(|e| format!("Could not restore config/{}: {e}", file.path))?;
        }
        Ok(())
    }

    fn remove(&self, id: &str) {
        let _ = std::fs::remove_file(self.manifest(id));
        self.collect_garbage();
    }

    fn prune(&self) {
        let stale: Vec<String> = self
            .list()
            .into_iter()
            .filter(|s| s.automatic)
            .skip(AUTOMATIC_KEPT)
            .map(|s| s.id)
            .collect();
        for id in &stale {
            let _ = std::fs::remove_file(self.manifest(id));
        }
        if !stale.is_empty() {
            self.collect_garbage();
        }
    }

    fn collect_garbage(&self) {
        let used: HashSet<String> = self
            .list()
            .into_iter()
            .flat_map(|s| {
                let config = s.config.into_iter().flatten().map(|f| f.sha1);
                s.files.into_iter().map(|f| f.sha1).chain(config)
            })
            .collect();
        if let Ok(entries) = std::fs::read_dir(self.root.join("objects")) {
            for entry in entries.flatten() {
                if !used.contains(entry.file_name().to_string_lossy().as_ref()) {
                    let _ = std::fs::remove_file(entry.path());
                }
            }
        }
    }
}

fn is_inside(path: &str) -> bool {
    !path.is_empty()
        && Path::new(path)
            .components()
            .all(|c| matches!(c, Component::Normal(_)))
}

fn config_files(config: &Path) -> Result<Vec<String>, String> {
    let mut found = Vec::new();
    let mut pending = vec![String::new()];
    while let Some(folder) = pending.pop() {
        let dir = config.join(&folder);
        if !dir.is_dir() {
            continue;
        }
        for entry in std::fs::read_dir(&dir).map_err(|e| e.to_string())? {
            let entry = entry.map_err(|e| e.to_string())?;
            let meta = entry.metadata().map_err(|e| e.to_string())?;
            let name = match entry.file_name().into_string() {
                Ok(name) if !meta.is_symlink() => name,
                _ => continue,
            };
            let path = if folder.is_empty() {
                name
            } else {
                format!("{folder}/{name}")
            };
            if meta.is_dir() {
                pending.push(path);
            } else if meta.len() <= MAX_CONFIG_FILE_BYTES {
                found.push(path);
            }
        }
    }
    found.sort();
    Ok(found)
}

async fn present_files(
    state: &AppState,
    instance: &Instance,
) -> Result<Vec<(SnapshotFile, PathBuf)>, String> {
    let entries = state
        .instances
        .list_mods(&instance.id.to_string())
        .await
        .map_err(|e| e.to_string())?;
    let mut files = Vec::new();
    for entry in entries {
        if let Some(path) = content_file_path(state, instance, &entry).filter(|p| p.exists()) {
            let sha1 = util::sha1_file(&path).await?;
            files.push((SnapshotFile { entry, sha1 }, path));
        }
    }
    Ok(files)
}

pub async fn take(
    state: &AppState,
    instance: &Instance,
    label: &str,
    automatic: bool,
) -> Result<String, String> {
    reconcile_disk(state, instance).await?;
    let store = Store::open(state, instance);
    let files = present_files(state, instance).await?;
    let config = state
        .profiles_dir
        .join(&instance.folder_name)
        .join(CONFIG_FOLDER);
    let mut snapshot = Snapshot {
        id: Uuid::new_v4().to_string(),
        label: label.to_string(),
        automatic,
        created_at: chrono::Utc::now().to_rfc3339(),
        minecraft_version: instance.minecraft_version.clone(),
        mod_loader: instance.mod_loader.as_str().to_string(),
        loader_version: instance.loader_version.clone(),
        files: files.iter().map(|(file, _)| file.clone()).collect(),
        config: None,
    };
    tokio::task::spawn_blocking(move || {
        std::fs::create_dir_all(&store.root).map_err(|e| e.to_string())?;
        for (file, path) in &files {
            store
                .keep_object(path, &file.sha1)
                .map_err(|e| format!("Could not store {}: {e}", file.entry.title))?;
        }
        if config.is_dir() {
            snapshot.config = Some(store.keep_config(&config)?);
        }
        let data = serde_json::to_vec(&snapshot).map_err(|e| e.to_string())?;
        let partial = store.manifest(&snapshot.id).with_extension("part");
        std::fs::write(&partial, data).map_err(|e| e.to_string())?;
        std::fs::rename(&partial, store.manifest(&snapshot.id)).map_err(|e| e.to_string())?;
        store.prune();
        Ok(snapshot.id)
    })
    .await
    .map_err(|e| e.to_string())?
}

fn content_key(entry: &InstanceMod) -> String {
    if entry.project_id.starts_with("local:") {
        format!("{}:{}", entry.project_type, entry.title.to_lowercase())
    } else {
        format!("{}:{}", entry.project_type, entry.project_id)
    }
}

fn summarize(snapshot: &Snapshot, current: &HashMap<String, (String, String)>) -> SnapshotSummary {
    let stored: HashMap<String, &SnapshotFile> = snapshot
        .files
        .iter()
        .map(|f| (content_key(&f.entry), f))
        .collect();
    let mut added = Vec::new();
    let mut changed = Vec::new();
    for (key, file) in &stored {
        match current.get(key) {
            None => added.push(file.entry.title.clone()),
            Some((_, sha1)) if *sha1 != file.sha1 => changed.push(file.entry.title.clone()),
            Some(_) => {}
        }
    }
    let mut removed: Vec<String> = current
        .iter()
        .filter(|(key, _)| !stored.contains_key(*key))
        .map(|(_, (title, _))| title.clone())
        .collect();
    added.sort();
    changed.sort();
    removed.sort();
    SnapshotSummary {
        id: snapshot.id.clone(),
        label: snapshot.label.clone(),
        automatic: snapshot.automatic,
        created_at: snapshot.created_at.clone(),
        minecraft_version: snapshot.minecraft_version.clone(),
        mod_loader: snapshot.mod_loader.clone(),
        added,
        removed,
        changed,
        file_count: snapshot.files.len(),
    }
}

#[tauri::command]
pub async fn list_snapshots(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<Vec<SnapshotSummary>, String> {
    let instance = load_instance(&state, &instance_id).await?;
    let snapshots = Store::open(&state, &instance).list();
    if snapshots.is_empty() {
        return Ok(Vec::new());
    }
    let current: HashMap<String, (String, String)> = present_files(&state, &instance)
        .await?
        .into_iter()
        .map(|(f, _)| (content_key(&f.entry), (f.entry.title, f.sha1)))
        .collect();
    Ok(snapshots.iter().map(|s| summarize(s, &current)).collect())
}

#[tauri::command]
pub async fn create_snapshot(
    state: State<'_, AppState>,
    instance_id: String,
    label: String,
) -> Result<(), String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    let label: String = label.trim().chars().take(80).collect();
    let label = if label.is_empty() {
        "Snapshot".to_string()
    } else {
        label
    };
    take(&state, &instance, &label, false).await.map(|_| ())
}

#[tauri::command]
pub async fn delete_snapshot(
    state: State<'_, AppState>,
    instance_id: String,
    snapshot_id: String,
) -> Result<(), String> {
    let instance = load_instance(&state, &instance_id).await?;
    let store = Store::open(&state, &instance);
    if !store.list().iter().any(|s| s.id == snapshot_id) {
        return Err("That snapshot does not exist.".to_string());
    }
    store.remove(&snapshot_id);
    Ok(())
}

#[tauri::command]
pub async fn restore_snapshot(
    state: State<'_, AppState>,
    instance_id: String,
    snapshot_id: String,
) -> Result<Instance, String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    let store = Store::open(&state, &instance);
    let snapshot = store
        .list()
        .into_iter()
        .find(|s| s.id == snapshot_id)
        .ok_or_else(|| "That snapshot does not exist.".to_string())?;
    for file in &snapshot.files {
        if !store.object(&file.sha1).exists() {
            return Err(format!(
                "{} is missing from this snapshot, so nothing was changed.",
                file.entry.title
            ));
        }
    }
    for file in snapshot.config.iter().flatten() {
        if !store.object(&file.sha1).exists() {
            return Err(format!(
                "config/{} is missing from this snapshot, so nothing was changed.",
                file.path
            ));
        }
    }
    take(&state, &instance, "Before restoring a snapshot", true).await?;

    for (file, path) in present_files(&state, &instance).await? {
        tokio::fs::remove_file(&path)
            .await
            .map_err(|e| format!("Could not replace {}: {e}", file.entry.title))?;
    }
    for entry in state
        .instances
        .list_mods(&instance_id)
        .await
        .map_err(|e| e.to_string())?
    {
        state
            .instances
            .remove_mod(&entry.id)
            .await
            .map_err(|e| e.to_string())?;
    }
    for file in &snapshot.files {
        let entry = &file.entry;
        if !entry.file_name.as_deref().is_some_and(is_safe_file_name) {
            continue;
        }
        let dir = content_dir(&state, &instance, &entry.project_type)?;
        tokio::fs::create_dir_all(&dir)
            .await
            .map_err(|e| e.to_string())?;
        if let Some(path) = content_file_path(&state, &instance, entry) {
            tokio::fs::copy(store.object(&file.sha1), path)
                .await
                .map_err(|e| format!("Could not restore {}: {e}", entry.title))?;
        }
        state
            .instances
            .add_mod(&NewInstanceMod {
                instance_id: instance_id.clone(),
                project_id: entry.project_id.clone(),
                project_type: entry.project_type.clone(),
                title: entry.title.clone(),
                icon_url: entry.icon_url.clone(),
                version_id: entry.version_id.clone(),
                version_name: entry.version_name.clone(),
                file_url: entry.file_url.clone(),
                file_name: entry.file_name.clone(),
                sha1: Some(file.sha1.clone()),
                enabled: entry.enabled,
            })
            .await
            .map_err(|e| e.to_string())?;
    }

    if let Some(files) = snapshot.config.clone() {
        let config = state
            .profiles_dir
            .join(&instance.folder_name)
            .join(CONFIG_FOLDER);
        tokio::task::spawn_blocking(move || store.restore_config(&files, &config))
            .await
            .map_err(|e| e.to_string())??;
    }

    state
        .instances
        .update(
            instance.id,
            UpdateInstanceRequest {
                minecraft_version: Some(snapshot.minecraft_version.clone()),
                mod_loader: Some(pretupid_core::instance::ModLoader::parse(
                    &snapshot.mod_loader,
                )),
                loader_version: Some(snapshot.loader_version.clone().unwrap_or_default()),
                ..Default::default()
            },
        )
        .await
        .map_err(|e| e.to_string())?
        .ok_or_else(|| "Instance not found".to_string())
}

pub fn remove_all(state: &AppState, instance: &Instance) {
    let _ = std::fs::remove_dir_all(Store::open(state, instance).root);
}

#[cfg(test)]
mod tests {
    use super::*;

    fn entry(project: &str, title: &str) -> InstanceMod {
        InstanceMod {
            id: Uuid::new_v4().to_string(),
            instance_id: String::new(),
            project_id: project.to_string(),
            project_type: "mod".to_string(),
            title: title.to_string(),
            icon_url: None,
            version_id: None,
            version_name: None,
            file_url: None,
            file_name: Some(format!("{project}.jar")),
            created_at: String::new(),
            enabled: true,
            sha1: None,
        }
    }

    fn snapshot(id: usize, automatic: bool, sha1: &str) -> Snapshot {
        Snapshot {
            id: format!("snapshot-{id}"),
            label: "Test".to_string(),
            automatic,
            created_at: format!("2026-01-{:02}T00:00:00Z", id + 1),
            minecraft_version: "26.3".to_string(),
            mod_loader: "fabric".to_string(),
            loader_version: None,
            files: vec![SnapshotFile {
                entry: entry("sodium", "Sodium"),
                sha1: sha1.to_string(),
            }],
            config: None,
        }
    }

    #[test]
    fn pruning_keeps_manual_snapshots_and_used_objects() {
        let root = tempfile::tempdir().unwrap();
        let store = Store {
            root: root.path().join("store"),
        };
        let jar = root.path().join("a.jar");
        std::fs::write(&jar, "jar").unwrap();
        for index in 0..AUTOMATIC_KEPT + 3 {
            let sha1 = format!("hash{index}");
            store.keep_object(&jar, &sha1).unwrap();
            let value = snapshot(index, index != 0, &sha1);
            std::fs::write(
                store.manifest(&value.id),
                serde_json::to_vec(&value).unwrap(),
            )
            .unwrap();
        }
        store.prune();
        let left = store.list();
        assert_eq!(left.len(), AUTOMATIC_KEPT + 1);
        assert!(left.iter().any(|s| !s.automatic));
        assert!(store.object("hash0").exists());
        assert!(!store.object("hash1").exists());
        assert!(!store.object("hash2").exists());
        assert!(store.object("hash3").exists());
    }

    #[test]
    fn configs_are_stored_once_and_restored_without_touching_large_files() {
        let root = tempfile::tempdir().unwrap();
        let store = Store {
            root: root.path().join("store"),
        };
        let config = root.path().join("config");
        std::fs::create_dir_all(config.join("mod/deep")).unwrap();
        std::fs::write(config.join("options.json"), "one").unwrap();
        std::fs::write(config.join("mod/deep/a.toml"), "same").unwrap();
        std::fs::write(config.join("mod/copy.toml"), "same").unwrap();
        let movie = vec![7u8; MAX_CONFIG_FILE_BYTES as usize + 1];
        std::fs::write(config.join("mod/movie.mp4"), &movie).unwrap();

        let files = store.keep_config(&config).unwrap();
        let paths: Vec<&str> = files.iter().map(|f| f.path.as_str()).collect();
        assert_eq!(paths, ["mod/copy.toml", "mod/deep/a.toml", "options.json"]);
        assert_eq!(
            std::fs::read_dir(store.root.join("objects"))
                .unwrap()
                .count(),
            2
        );

        std::fs::write(config.join("options.json"), "two").unwrap();
        std::fs::write(config.join("new.json"), "new").unwrap();
        std::fs::create_dir_all(config.join("other/deep")).unwrap();
        std::fs::write(config.join("other/deep/new.json"), "new").unwrap();
        std::fs::remove_dir_all(config.join("mod/deep")).unwrap();
        std::fs::write(config.join("mod/deep"), "now a file").unwrap();
        std::fs::remove_file(config.join("mod/copy.toml")).unwrap();
        std::fs::create_dir(config.join("mod/copy.toml")).unwrap();
        std::fs::write(config.join("later.mp4"), &movie).unwrap();
        store.restore_config(&files, &config).unwrap();

        assert_eq!(store.keep_config(&config).unwrap(), files);
        assert_eq!(std::fs::read(config.join("mod/movie.mp4")).unwrap(), movie);
        assert!(config.join("later.mp4").exists());
        assert!(!config.join("new.json").exists());
        assert!(!config.join("other").exists());
    }

    #[test]
    fn config_paths_cannot_leave_the_folder() {
        assert!(is_inside("a/b.toml"));
        for path in ["", "../a", "a/../../b", "/a", "C:/a"] {
            assert!(
                !is_inside(path) || cfg!(not(windows)) && path == "C:/a",
                "{path}"
            );
        }
    }

    #[test]
    fn differences_describe_what_a_restore_would_do() {
        let current = HashMap::from([
            (
                "mod:sodium".to_string(),
                ("Sodium".to_string(), "new".to_string()),
            ),
            (
                "mod:iris".to_string(),
                ("Iris".to_string(), "x".to_string()),
            ),
        ]);
        let mut value = snapshot(0, false, "old");
        value.files.push(SnapshotFile {
            entry: entry("lithium", "Lithium"),
            sha1: "y".to_string(),
        });
        let summary = summarize(&value, &current);
        assert_eq!(summary.changed, vec!["Sodium"]);
        assert_eq!(summary.added, vec!["Lithium"]);
        assert_eq!(summary.removed, vec!["Iris"]);
    }
}
