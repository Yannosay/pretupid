use std::collections::{BTreeSet, HashMap, HashSet};
use std::path::PathBuf;

use pretupid_core::instance::{Instance, InstanceMod, ModLoader};
use serde::{Deserialize, Serialize};
use tauri::State;

use super::content::{
    content_file_path, ensure_idle, load_instance, reconcile_disk, set_entry_enabled,
};
use super::metadata::{self, ModMetadata};
use super::snapshots;
use crate::state::AppState;

#[derive(Debug, Clone, Serialize, PartialEq)]
pub struct HealthIssue {
    pub kind: &'static str,
    pub message: String,
    pub mod_ids: Vec<String>,
    pub search: Option<String>,
}

#[derive(Debug, Serialize)]
pub struct HealthReport {
    pub checked: usize,
    pub issues: Vec<HealthIssue>,
}

#[derive(Debug, Clone)]
struct Installed {
    entry_id: String,
    title: String,
    mods: Vec<ModMetadata>,
    readable: bool,
}

async fn read_installed(
    state: &AppState,
    instance: &Instance,
    include: impl Fn(&InstanceMod) -> bool,
) -> Result<Vec<Installed>, String> {
    reconcile_disk(state, instance).await?;
    let files: Vec<(InstanceMod, PathBuf)> = state
        .instances
        .list_mods(&instance.id.to_string())
        .await
        .map_err(|e| e.to_string())?
        .into_iter()
        .filter(|entry| entry.project_type == "mod" && include(entry))
        .filter_map(|entry| {
            let path = content_file_path(state, instance, &entry)?;
            path.exists().then_some((entry, path))
        })
        .collect();
    tokio::task::spawn_blocking(move || {
        files
            .into_iter()
            .map(|(entry, path)| {
                let mods = metadata::read_jar(&path);
                Installed {
                    entry_id: entry.id,
                    title: entry.title,
                    readable: mods.is_some(),
                    mods: mods.unwrap_or_default(),
                }
            })
            .collect()
    })
    .await
    .map_err(|e| e.to_string())
}

fn find_issues(installed: &[Installed], loader: &ModLoader) -> Vec<HealthIssue> {
    let mut issues = Vec::new();
    let mut owners: HashMap<&str, Vec<&Installed>> = HashMap::new();
    let mut available: HashSet<&str> = HashSet::new();
    for item in installed {
        for metadata in &item.mods {
            owners.entry(&metadata.id).or_default().push(item);
            available.insert(&metadata.id);
            available.extend(metadata.provides.iter().map(String::as_str));
        }
    }

    for item in installed.iter().filter(|i| !i.readable) {
        issues.push(HealthIssue {
            kind: "damaged",
            message: format!("{} is damaged and cannot be opened.", item.title),
            mod_ids: vec![item.entry_id.clone()],
            search: None,
        });
    }

    let mut duplicates: Vec<_> = owners.iter().filter(|(_, items)| items.len() > 1).collect();
    duplicates.sort_by_key(|(id, _)| **id);
    let mut reported: HashSet<Vec<String>> = HashSet::new();
    for (_, items) in duplicates {
        let mod_ids: Vec<String> = items.iter().map(|i| i.entry_id.clone()).collect();
        if reported.insert(mod_ids.clone()) {
            issues.push(HealthIssue {
                kind: "duplicate",
                message: format!("{} is installed {} times.", items[0].title, items.len()),
                mod_ids,
                search: None,
            });
        }
    }

    let connector = available.contains("connector") || available.contains("connectormod");
    let expected = match loader {
        ModLoader::Fabric | ModLoader::Modrinth => "fabric",
        ModLoader::Quilt => "quilt",
        ModLoader::Forge => "forge",
        ModLoader::NeoForge => "neoforge",
        ModLoader::Vanilla => return issues,
    };
    for item in installed {
        if item.mods.is_empty() || connector {
            continue;
        }
        let supported: BTreeSet<&str> = item
            .mods
            .iter()
            .flat_map(|m| m.loaders.iter().copied())
            .collect();
        if !supported.contains(expected) && !(expected == "neoforge" && supported.contains("forge"))
        {
            issues.push(HealthIssue {
                kind: "loader",
                message: format!(
                    "{} is made for {}, but this instance uses {}.",
                    item.title,
                    supported.into_iter().collect::<Vec<_>>().join(" and "),
                    expected
                ),
                mod_ids: vec![item.entry_id.clone()],
                search: None,
            });
            continue;
        }
        let mut required: BTreeSet<&String> = BTreeSet::new();
        for metadata in item.mods.iter().filter(|m| m.loaders.contains(&expected)) {
            required.extend(&metadata.requires);
            for conflict in &metadata.conflicts {
                if let Some(others) = owners.get(conflict.as_str()) {
                    issues.push(HealthIssue {
                        kind: "conflict",
                        message: format!(
                            "{} does not work together with {}.",
                            item.title, others[0].title
                        ),
                        mod_ids: vec![item.entry_id.clone(), others[0].entry_id.clone()],
                        search: None,
                    });
                }
            }
        }
        for missing in required {
            if available.contains(missing.as_str()) || metadata::is_platform_id(missing) {
                continue;
            }
            issues.push(HealthIssue {
                kind: "missing",
                message: format!("{} needs {missing}, which is not installed.", item.title),
                mod_ids: vec![item.entry_id.clone()],
                search: Some(missing.clone()),
            });
        }
    }
    issues
}

#[tauri::command]
pub async fn check_instance_health(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<HealthReport, String> {
    let instance = load_instance(&state, &instance_id).await?;
    let installed = read_installed(&state, &instance, |entry| entry.enabled).await?;
    Ok(HealthReport {
        checked: installed.len(),
        issues: find_issues(&installed, &instance.mod_loader),
    })
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
struct Search {
    original: Vec<String>,
    suspects: Vec<String>,
    active: Vec<String>,
    rounds: u32,
}

#[derive(Debug, Serialize)]
pub struct CrashFinderMod {
    pub id: String,
    pub title: String,
    pub icon_url: Option<String>,
}

#[derive(Debug, Serialize)]
pub struct CrashFinderState {
    pub phase: &'static str,
    pub round: u32,
    pub rounds_left: u32,
    pub active: usize,
    pub suspects: Vec<CrashFinderMod>,
}

type Requirements = HashMap<String, HashSet<String>>;

fn closure(start: &[String], requirements: &Requirements) -> BTreeSet<String> {
    let mut selected: BTreeSet<String> = start.iter().cloned().collect();
    let mut queue: Vec<String> = start.to_vec();
    while let Some(id) = queue.pop() {
        for needed in requirements.get(&id).into_iter().flatten() {
            if selected.insert(needed.clone()) {
                queue.push(needed.clone());
            }
        }
    }
    selected
}

fn next_test(suspects: &[String], requirements: &Requirements) -> Option<Vec<String>> {
    if suspects.len() < 2 {
        return None;
    }
    let half = suspects.len() / 2;
    let mut selected: BTreeSet<String> = BTreeSet::new();
    let mut best: Option<BTreeSet<String>> = None;
    let mut ordered: Vec<&String> = suspects.iter().collect();
    ordered.sort_by_key(|id| closure(std::slice::from_ref(*id), requirements).len());
    for id in ordered {
        let mut candidate = selected.clone();
        candidate.extend(closure(std::slice::from_ref(id), requirements));
        let covered = suspects.iter().filter(|s| candidate.contains(*s)).count();
        if covered >= suspects.len() {
            continue;
        }
        selected = candidate;
        best = Some(selected.clone());
        if covered >= half {
            break;
        }
    }
    best.map(|set| set.into_iter().collect())
}

fn narrow(search: &Search, crashed: bool) -> Vec<String> {
    let active: HashSet<&String> = search.active.iter().collect();
    search
        .suspects
        .iter()
        .filter(|id| active.contains(id) == crashed)
        .cloned()
        .collect()
}

fn search_file(state: &AppState, instance: &Instance) -> PathBuf {
    state
        .data_dir("crash-finder")
        .join(format!("{}.json", instance.id))
}

fn read_search(state: &AppState, instance: &Instance) -> Option<Search> {
    serde_json::from_slice(&std::fs::read(search_file(state, instance)).ok()?).ok()
}

fn write_search(state: &AppState, instance: &Instance, search: &Search) -> Result<(), String> {
    let path = search_file(state, instance);
    if let Some(parent) = path.parent() {
        std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    }
    let data = serde_json::to_vec(search).map_err(|e| e.to_string())?;
    std::fs::write(path, data).map_err(|e| e.to_string())
}

async fn activate(state: &AppState, original: &[String], active: &[String]) -> Result<(), String> {
    for id in original {
        if state
            .instances
            .get_mod_by_id(id)
            .await
            .map_err(|e| e.to_string())?
            .is_some()
        {
            set_entry_enabled(state, id, active.contains(id)).await?;
        }
    }
    Ok(())
}

async fn requirements(
    state: &AppState,
    instance: &Instance,
    original: &[String],
) -> Result<Requirements, String> {
    let installed = read_installed(state, instance, |entry| original.contains(&entry.id)).await?;
    let mut providers: HashMap<&str, &str> = HashMap::new();
    for item in &installed {
        for metadata in &item.mods {
            for id in metadata.provides.iter().chain([&metadata.id]) {
                providers.entry(id).or_insert(&item.entry_id);
            }
        }
    }
    for item in &installed {
        for metadata in &item.mods {
            providers.insert(&metadata.id, &item.entry_id);
        }
    }
    Ok(installed
        .iter()
        .map(|item| {
            let needed = item
                .mods
                .iter()
                .flat_map(|m| &m.requires)
                .filter_map(|id| providers.get(id.as_str()))
                .filter(|id| **id != item.entry_id)
                .map(|id| id.to_string())
                .collect();
            (item.entry_id.clone(), needed)
        })
        .collect())
}

async fn describe(state: &AppState, search: Option<&Search>) -> Result<CrashFinderState, String> {
    let search = match search {
        Some(search) => search,
        None => {
            return Ok(CrashFinderState {
                phase: "idle",
                round: 0,
                rounds_left: 0,
                active: 0,
                suspects: Vec::new(),
            })
        }
    };
    let mut suspects = Vec::new();
    for id in &search.suspects {
        if let Some(entry) = state
            .instances
            .get_mod_by_id(id)
            .await
            .map_err(|e| e.to_string())?
        {
            suspects.push(CrashFinderMod {
                id: entry.id,
                title: entry.title,
                icon_url: entry.icon_url,
            });
        }
    }
    let testing = !search.active.is_empty();
    Ok(CrashFinderState {
        phase: if testing {
            "testing"
        } else if suspects.is_empty() {
            "inconclusive"
        } else {
            "found"
        },
        round: search.rounds,
        rounds_left: usize::BITS - search.suspects.len().saturating_sub(1).leading_zeros(),
        active: search.active.len(),
        suspects,
    })
}

#[tauri::command]
pub async fn crash_finder_state(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<CrashFinderState, String> {
    let instance = load_instance(&state, &instance_id).await?;
    describe(&state, read_search(&state, &instance).as_ref()).await
}

#[tauri::command]
pub async fn crash_finder_start(
    state: State<'_, AppState>,
    instance_id: String,
) -> Result<CrashFinderState, String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    if read_search(&state, &instance).is_some() {
        return Err("A search is already running for this instance.".to_string());
    }
    let installed = read_installed(&state, &instance, |entry| entry.enabled).await?;
    let original: Vec<String> = installed.iter().map(|i| i.entry_id.clone()).collect();
    if original.len() < 2 {
        return Err("At least two enabled mods are needed to search for a culprit.".to_string());
    }
    snapshots::take(&state, &instance, "Before searching for a crash", true).await?;
    let needed = requirements(&state, &instance, &original).await?;
    let active = next_test(&original, &needed).ok_or_else(|| {
        "These mods all depend on each other, so they cannot be tested separately.".to_string()
    })?;
    let search = Search {
        suspects: original.clone(),
        original,
        active,
        rounds: 1,
    };
    write_search(&state, &instance, &search)?;
    activate(&state, &search.original, &search.active).await?;
    describe(&state, Some(&search)).await
}

#[tauri::command]
pub async fn crash_finder_answer(
    state: State<'_, AppState>,
    instance_id: String,
    crashed: bool,
) -> Result<CrashFinderState, String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    let mut search = read_search(&state, &instance)
        .filter(|s| !s.active.is_empty())
        .ok_or_else(|| "No search is running for this instance.".to_string())?;
    search.suspects = narrow(&search, crashed);
    let needed = requirements(&state, &instance, &search.original).await?;
    search.active = next_test(&search.suspects, &needed).unwrap_or_default();
    if !search.active.is_empty() {
        search.rounds += 1;
    }
    write_search(&state, &instance, &search)?;
    let enabled = if search.active.is_empty() {
        &search.original
    } else {
        &search.active
    };
    activate(&state, &search.original, enabled).await?;
    describe(&state, Some(&search)).await
}

#[tauri::command]
pub async fn crash_finder_finish(
    state: State<'_, AppState>,
    instance_id: String,
    disable_suspects: bool,
) -> Result<CrashFinderState, String> {
    let instance = load_instance(&state, &instance_id).await?;
    ensure_idle(&state, &instance_id)?;
    if let Some(search) = read_search(&state, &instance) {
        let keep: Vec<String> = search
            .original
            .iter()
            .filter(|id| {
                !(disable_suspects && search.active.is_empty() && search.suspects.contains(id))
            })
            .cloned()
            .collect();
        activate(&state, &search.original, &keep).await?;
        std::fs::remove_file(search_file(&state, &instance)).map_err(|e| e.to_string())?;
    }
    describe(&state, None).await
}

pub fn forget(state: &AppState, instance: &Instance) {
    let _ = std::fs::remove_file(search_file(state, instance));
}

#[cfg(test)]
mod tests {
    use super::*;

    fn installed(id: &str, loaders: Vec<&'static str>, requires: &[&str]) -> Installed {
        Installed {
            entry_id: format!("entry-{id}"),
            title: id.to_string(),
            readable: true,
            mods: vec![ModMetadata {
                id: id.to_string(),
                name: id.to_string(),
                loaders,
                requires: requires.iter().map(|s| s.to_string()).collect(),
                ..Default::default()
            }],
        }
    }

    fn kinds(issues: &[HealthIssue]) -> Vec<&'static str> {
        issues.iter().map(|i| i.kind).collect()
    }

    #[test]
    fn a_healthy_instance_has_no_issues() {
        let mods = [
            installed(
                "sodium",
                vec!["fabric", "quilt"],
                &["fabric-api", "minecraft"],
            ),
            installed(
                "fabric-api",
                vec!["fabric", "quilt"],
                &["fabricloader", "java"],
            ),
        ];
        assert!(find_issues(&mods, &ModLoader::Fabric).is_empty());
    }

    #[test]
    fn missing_duplicate_and_wrong_loader_mods_are_reported() {
        let mods = [
            installed("sodium", vec!["fabric"], &["fabric-api"]),
            installed("sodium", vec!["fabric"], &[]),
            installed("create", vec!["forge"], &[]),
        ];
        let issues = find_issues(&mods, &ModLoader::Fabric);
        assert_eq!(kinds(&issues), vec!["duplicate", "missing", "loader"]);
        assert_eq!(issues[1].search.as_deref(), Some("fabric-api"));
    }

    fn simulate(count: usize, needed: &Requirements, culprit: &str) -> (Vec<String>, u32) {
        let original: Vec<String> = (0..count).map(|i| format!("m{i:03}")).collect();
        let mut search = Search {
            suspects: original.clone(),
            active: next_test(&original, needed).unwrap(),
            original,
            rounds: 1,
        };
        loop {
            let active: HashSet<&String> = search.active.iter().collect();
            for id in &search.active {
                for dependency in needed.get(id).into_iter().flatten() {
                    assert!(active.contains(dependency), "{id} lost {dependency}");
                }
            }
            let crashed = search.active.iter().any(|id| id == culprit);
            let before = search.suspects.len();
            search.suspects = narrow(&search, crashed);
            assert!(search.suspects.len() < before);
            match next_test(&search.suspects, needed) {
                Some(active) => {
                    search.active = active;
                    search.rounds += 1;
                }
                None => return (search.suspects, search.rounds),
            }
        }
    }

    #[test]
    fn every_culprit_is_found_in_few_rounds() {
        for index in 0..100 {
            let culprit = format!("m{index:03}");
            let (found, rounds) = simulate(100, &Requirements::new(), &culprit);
            assert_eq!(found, vec![culprit]);
            assert!(rounds <= 8, "{rounds}");
        }
    }

    #[test]
    fn dependencies_stay_enabled_and_the_culprit_is_still_found() {
        let mut needed = Requirements::new();
        for index in 1..60 {
            let mut set = HashSet::from(["m000".to_string()]);
            if index % 3 == 0 {
                set.insert(format!("m{:03}", index - 1));
            }
            needed.insert(format!("m{index:03}"), set);
        }
        for index in 0..60 {
            let culprit = format!("m{index:03}");
            let (found, _) = simulate(60, &needed, &culprit);
            assert!(found.contains(&culprit), "{culprit}: {found:?}");
            assert!(found.len() <= 2, "{culprit}: {found:?}");
        }
    }

    #[test]
    fn mutually_dependent_mods_cannot_be_split() {
        let needed = Requirements::from([
            ("a".to_string(), HashSet::from(["b".to_string()])),
            ("b".to_string(), HashSet::from(["a".to_string()])),
        ]);
        assert!(next_test(&["a".to_string(), "b".to_string()], &needed).is_none());
    }
}
