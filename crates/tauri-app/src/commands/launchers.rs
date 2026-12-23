use std::path::{Path, PathBuf};

use pretupid_core::instance::{CreateInstanceRequest, Instance, ModLoader};
use serde::Serialize;
use sqlx::sqlite::SqliteConnectOptions;
use sqlx::ConnectOptions;
use tauri::State;

use super::content::reconcile_disk;
use super::util;
use crate::state::AppState;

const SKIPPED: &[&str] = &[
    "logs",
    "crash-reports",
    ".mixin.out",
    ".fabric",
    "webcache2",
];

#[derive(Debug, Clone, Serialize, PartialEq)]
pub struct ForeignInstance {
    pub key: String,
    pub launcher: &'static str,
    pub name: String,
    pub minecraft_version: String,
    pub mod_loader: String,
    pub loader_version: Option<String>,
    #[serde(skip)]
    game_dir: PathBuf,
}

fn json(path: &Path) -> Option<serde_json::Value> {
    serde_json::from_slice(&std::fs::read(path).ok()?).ok()
}

fn text(value: &serde_json::Value, pointer: &str) -> Option<String> {
    value
        .pointer(pointer)?
        .as_str()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(String::from)
}

fn folder_name(path: &Path) -> String {
    path.file_name()
        .map(|n| n.to_string_lossy().to_string())
        .unwrap_or_default()
}

fn subfolders(path: &Path) -> Vec<PathBuf> {
    std::fs::read_dir(path)
        .map(|entries| {
            entries
                .flatten()
                .map(|e| e.path())
                .filter(|p| p.is_dir())
                .collect()
        })
        .unwrap_or_default()
}

fn read_prism(dir: &Path, launcher: &'static str) -> Option<ForeignInstance> {
    let pack = json(&dir.join("mmc-pack.json"))?;
    let mut minecraft = None;
    let mut loader = ("vanilla", None);
    for component in pack.get("components")?.as_array()? {
        let version = text(component, "/version");
        match component.get("uid").and_then(serde_json::Value::as_str) {
            Some("net.minecraft") => minecraft = version,
            Some("net.fabricmc.fabric-loader") => loader = ("fabric", version),
            Some("org.quiltmc.quilt-loader") => loader = ("quilt", version),
            Some("net.minecraftforge") => loader = ("forge", version),
            Some("net.neoforged") => loader = ("neoforge", version),
            _ => {}
        }
    }
    let game_dir = [".minecraft", "minecraft"]
        .iter()
        .map(|name| dir.join(name))
        .find(|path| path.is_dir())?;
    let name = std::fs::read_to_string(dir.join("instance.cfg"))
        .ok()
        .and_then(|cfg| {
            cfg.lines()
                .find_map(|line| line.strip_prefix("name="))
                .map(|name| name.trim().trim_matches('"').to_string())
        })
        .filter(|name| !name.is_empty())
        .unwrap_or_else(|| folder_name(dir));
    Some(ForeignInstance {
        key: dir.display().to_string(),
        launcher,
        name,
        minecraft_version: minecraft?,
        mod_loader: loader.0.to_string(),
        loader_version: loader.1,
        game_dir,
    })
}

fn read_curseforge(dir: &Path) -> Option<ForeignInstance> {
    let data = json(&dir.join("minecraftinstance.json"))?;
    let raw = text(&data, "/baseModLoader/name").unwrap_or_default();
    let minecraft_version =
        text(&data, "/gameVersion").or_else(|| text(&data, "/baseModLoader/minecraftVersion"))?;
    let (mod_loader, loader_version) = match raw.split_once('-') {
        Some(("fabric", rest)) => ("fabric", rest.split('-').next()),
        Some(("quilt", rest)) => ("quilt", rest.split('-').next()),
        Some(("neoforge", rest)) => (
            "neoforge",
            Some(
                rest.strip_prefix(&format!("{minecraft_version}-"))
                    .unwrap_or(rest),
            ),
        ),
        Some(("forge", rest)) => ("forge", Some(rest)),
        _ => ("vanilla", None),
    };
    Some(ForeignInstance {
        key: dir.display().to_string(),
        launcher: "CurseForge",
        name: text(&data, "/name").unwrap_or_else(|| folder_name(dir)),
        minecraft_version,
        mod_loader: mod_loader.to_string(),
        loader_version: loader_version.map(String::from),
        game_dir: dir.to_path_buf(),
    })
}

#[derive(sqlx::FromRow)]
struct ModrinthRow {
    path: String,
    name: String,
    game_version: String,
    loader: String,
    loader_version: Option<String>,
}

const MODRINTH_QUERIES: &[&str] = &[
    "SELECT i.path, i.name, c.game_version, c.loader, c.loader_version FROM instances i JOIN instance_content_sets c ON c.id = i.applied_content_set_id",
    "SELECT path, name, game_version, mod_loader AS loader, mod_loader_version AS loader_version FROM profiles",
];

async fn read_modrinth(root: &Path) -> Vec<ForeignInstance> {
    let database = root.join("app.db");
    if !database.is_file() {
        return Vec::new();
    }
    let mut connection = match SqliteConnectOptions::new()
        .filename(&database)
        .read_only(true)
        .connect()
        .await
    {
        Ok(connection) => connection,
        Err(error) => {
            tracing::warn!("could not read the Modrinth App database: {error}");
            return Vec::new();
        }
    };
    let mut rows: Vec<ModrinthRow> = Vec::new();
    for query in MODRINTH_QUERIES {
        if let Ok(found) = sqlx::query_as(query).fetch_all(&mut connection).await {
            rows = found;
            break;
        }
    }
    rows.into_iter()
        .filter_map(|row| {
            let game_dir = root.join("profiles").join(&row.path);
            game_dir.is_dir().then(|| ForeignInstance {
                key: game_dir.display().to_string(),
                launcher: "Modrinth App",
                name: row.name,
                minecraft_version: row.game_version,
                mod_loader: row.loader.to_lowercase(),
                loader_version: row.loader_version.filter(|v| !v.is_empty()),
                game_dir,
            })
        })
        .collect()
}

fn data_roots() -> (Vec<PathBuf>, PathBuf) {
    let home = PathBuf::from(
        std::env::var(if cfg!(windows) { "USERPROFILE" } else { "HOME" }).unwrap_or_default(),
    );
    let roots = if cfg!(windows) {
        ["APPDATA", "LOCALAPPDATA"]
            .iter()
            .filter_map(|key| std::env::var_os(key).map(PathBuf::from))
            .collect()
    } else if cfg!(target_os = "macos") {
        vec![home.join("Library").join("Application Support")]
    } else {
        vec![
            home.join(".local").join("share"),
            home.join(".var/app/org.prismlauncher.PrismLauncher/data"),
            home.join(".var/app/com.modrinth.ModrinthApp/data"),
        ]
    };
    (roots, home)
}

async fn discover() -> Vec<ForeignInstance> {
    let (roots, home) = data_roots();
    let mut found = Vec::new();
    for root in &roots {
        for (folder, launcher) in [
            ("PrismLauncher", "Prism Launcher"),
            ("PolyMC", "PolyMC"),
            ("MultiMC", "MultiMC"),
        ] {
            found.extend(
                subfolders(&root.join(folder).join("instances"))
                    .iter()
                    .filter_map(|dir| read_prism(dir, launcher)),
            );
        }
        for folder in ["ModrinthApp", "com.modrinth.theseus"] {
            found.extend(read_modrinth(&root.join(folder)).await);
        }
    }
    for base in [
        home.join("curseforge"),
        home.join("Documents").join("curseforge"),
    ] {
        found.extend(
            subfolders(&base.join("minecraft").join("Instances"))
                .iter()
                .filter_map(|dir| read_curseforge(dir)),
        );
    }
    found.retain(|i| mc_launch::VersionResolver::is_valid_version_id(&i.minecraft_version));
    found.sort_by_key(|i| (i.launcher, i.name.to_lowercase()));
    found
}

#[tauri::command]
pub async fn list_foreign_instances() -> Vec<ForeignInstance> {
    discover().await
}

#[tauri::command]
pub async fn import_foreign_instance(
    state: State<'_, AppState>,
    key: String,
) -> Result<Instance, String> {
    let source = discover()
        .await
        .into_iter()
        .find(|i| i.key == key)
        .ok_or_else(|| "That instance no longer exists.".to_string())?;
    let name: String = source.name.trim().chars().take(64).collect();
    let instance = state
        .create_instance(CreateInstanceRequest {
            name: if name.is_empty() {
                "Imported instance".to_string()
            } else {
                name
            },
            description: String::new(),
            minecraft_version: source.minecraft_version,
            mod_loader: ModLoader::parse(&source.mod_loader),
            loader_version: source.loader_version,
        })
        .await?;
    let target = state.profiles_dir.join(&instance.folder_name);
    let copy_target = target.clone();
    let copied = tokio::task::spawn_blocking(move || {
        util::copy_dir_recursive(&source.game_dir, &copy_target, SKIPPED)
    })
    .await
    .map_err(|e| e.to_string())
    .and_then(|result| result);
    if let Err(error) = copied {
        let _ = state.instances.delete(instance.id).await;
        let _ = tokio::fs::remove_dir_all(&target).await;
        return Err(format!("Could not copy the instance: {error}"));
    }
    reconcile_disk(&state, &instance).await?;
    Ok(instance)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn prism_instances() {
        let root = tempfile::tempdir().unwrap();
        let dir = root.path().join("folder");
        std::fs::create_dir_all(dir.join(".minecraft")).unwrap();
        std::fs::write(dir.join("instance.cfg"), "[General]\nname=My Pack\n").unwrap();
        std::fs::write(
            dir.join("mmc-pack.json"),
            r#"{"components":[{"uid":"net.minecraft","version":"1.21.1"},{"uid":"net.neoforged","version":"21.1.90"}]}"#,
        )
        .unwrap();
        let found = read_prism(&dir, "Prism Launcher").unwrap();
        assert_eq!(found.name, "My Pack");
        assert_eq!(found.minecraft_version, "1.21.1");
        assert_eq!(found.mod_loader, "neoforge");
        assert_eq!(found.loader_version.as_deref(), Some("21.1.90"));
    }

    #[test]
    fn curseforge_loader_names() {
        let root = tempfile::tempdir().unwrap();
        for (raw, loader, version) in [
            ("fabric-0.16.9-1.21.1", "fabric", Some("0.16.9")),
            ("forge-47.3.0", "forge", Some("47.3.0")),
            ("neoforge-21.1.90", "neoforge", Some("21.1.90")),
            ("neoforge-1.21.1-21.1.90", "neoforge", Some("21.1.90")),
            ("", "vanilla", None),
        ] {
            std::fs::write(
                root.path().join("minecraftinstance.json"),
                format!(
                    r#"{{"name":"Pack","gameVersion":"1.21.1","baseModLoader":{{"name":"{raw}"}}}}"#
                ),
            )
            .unwrap();
            let found = read_curseforge(root.path()).unwrap();
            assert_eq!(found.mod_loader, loader);
            assert_eq!(found.loader_version.as_deref(), version);
        }
    }

    #[test]
    fn damaged_folders_are_ignored() {
        let root = tempfile::tempdir().unwrap();
        std::fs::write(root.path().join("mmc-pack.json"), "{").unwrap();
        std::fs::write(root.path().join("minecraftinstance.json"), "[]").unwrap();
        assert!(read_prism(root.path(), "Prism Launcher").is_none());
        assert!(read_curseforge(root.path()).is_none());
    }
}
