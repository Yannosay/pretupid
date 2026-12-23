use std::path::{Path, PathBuf};

use pretupid_core::instance::is_safe_file_name;
use serde::Serialize;
use tauri::ipc::Response;
use tauri::State;

use super::content::load_instance;
use crate::state::AppState;

const MAX_IMAGE_BYTES: u64 = 64 * 1024 * 1024;
const EXTENSIONS: &[&str] = &["png", "jpg", "jpeg", "webp"];

#[derive(Debug, Serialize)]
pub struct Screenshot {
    pub instance_id: String,
    pub instance_name: String,
    pub file_name: String,
    pub taken_at: String,
    pub size_bytes: u64,
}

fn has_image_extension(name: &str) -> bool {
    Path::new(name)
        .extension()
        .and_then(|e| e.to_str())
        .is_some_and(|e| EXTENSIONS.contains(&e.to_ascii_lowercase().as_str()))
}

#[tauri::command]
pub async fn list_screenshots(
    state: State<'_, AppState>,
    instance_id: Option<String>,
) -> Result<Vec<Screenshot>, String> {
    let instances = match instance_id {
        Some(id) => vec![load_instance(&state, &id).await?],
        None => state.instances.list().await.map_err(|e| e.to_string())?,
    };
    let mut shots = Vec::new();
    for instance in instances {
        let dir = state
            .profiles_dir
            .join(&instance.folder_name)
            .join("screenshots");
        let entries = match std::fs::read_dir(dir) {
            Ok(entries) => entries,
            Err(_) => continue,
        };
        for entry in entries.flatten() {
            let file_name = entry.file_name().to_string_lossy().to_string();
            let meta = match entry.metadata() {
                Ok(meta) if meta.is_file() && has_image_extension(&file_name) => meta,
                _ => continue,
            };
            let taken_at = meta
                .modified()
                .map(|t| chrono::DateTime::<chrono::Utc>::from(t).to_rfc3339())
                .unwrap_or_default();
            shots.push(Screenshot {
                instance_id: instance.id.to_string(),
                instance_name: instance.name.clone(),
                file_name,
                taken_at,
                size_bytes: meta.len(),
            });
        }
    }
    shots.sort_by(|a, b| b.taken_at.cmp(&a.taken_at));
    Ok(shots)
}

async fn screenshot_path(
    state: &AppState,
    instance_id: &str,
    file_name: &str,
) -> Result<PathBuf, String> {
    if !is_safe_file_name(file_name) || !has_image_extension(file_name) {
        return Err("That screenshot does not exist.".to_string());
    }
    let instance = load_instance(state, instance_id).await?;
    let path = state
        .profiles_dir
        .join(&instance.folder_name)
        .join("screenshots")
        .join(file_name);
    match tokio::fs::symlink_metadata(&path).await {
        Ok(meta) if meta.is_file() && meta.len() <= MAX_IMAGE_BYTES => Ok(path),
        _ => Err("That screenshot does not exist.".to_string()),
    }
}

#[tauri::command]
pub async fn read_screenshot(
    state: State<'_, AppState>,
    instance_id: String,
    file_name: String,
) -> Result<Response, String> {
    let path = screenshot_path(&state, &instance_id, &file_name).await?;
    tokio::fs::read(path)
        .await
        .map(Response::new)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn delete_screenshot(
    state: State<'_, AppState>,
    instance_id: String,
    file_name: String,
) -> Result<(), String> {
    let path = screenshot_path(&state, &instance_id, &file_name).await?;
    tokio::fs::remove_file(path)
        .await
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn read_background_image(path: String) -> Result<Response, String> {
    let path = PathBuf::from(path);
    if !has_image_extension(&path.to_string_lossy()) {
        return Err("Choose a PNG, JPEG or WebP image.".to_string());
    }
    match tokio::fs::metadata(&path).await {
        Ok(meta) if meta.is_file() && meta.len() <= MAX_IMAGE_BYTES => {}
        Ok(_) => return Err("Background images must be smaller than 64 MB.".to_string()),
        Err(_) => return Err("The background image could not be found.".to_string()),
    }
    tokio::fs::read(path)
        .await
        .map(Response::new)
        .map_err(|e| e.to_string())
}
