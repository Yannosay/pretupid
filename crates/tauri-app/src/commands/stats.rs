use pretupid_core::instance::PlaySession;
use tauri::State;

use crate::state::AppState;

const MAX_DAYS: i64 = 366;

#[tauri::command]
pub async fn list_play_sessions(
    state: State<'_, AppState>,
    days: i64,
) -> Result<Vec<PlaySession>, String> {
    let since = chrono::Utc::now() - chrono::Duration::days(days.clamp(1, MAX_DAYS));
    state
        .instances
        .play_sessions_since(since)
        .await
        .map_err(|e| e.to_string())
}
