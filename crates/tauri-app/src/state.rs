use mc_launch::version::VersionResolver;
use modrinth_client::ModrinthClient;
use pretupid_core::instance::{
    CreateInstanceRequest, Instance, InstanceRepository, InstanceSettings,
};
use pretupid_core::profile::SkinRepository;
use pretupid_core::settings::SettingsRepository;
use sqlx::SqlitePool;
use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::Mutex;
use tokio::sync::watch;

pub const DELETED_PREFIX: &str = ".deleted-";

pub struct AppState {
    pub pool: SqlitePool,
    pub instances: InstanceRepository,
    pub skins: SkinRepository,
    pub settings: SettingsRepository,
    pub resolver: VersionResolver,
    pub modrinth: ModrinthClient,
    pub profiles_dir: PathBuf,
    pub caches_dir: PathBuf,
    pub skins_dir: PathBuf,
    pub cancel_channels: Mutex<HashMap<String, watch::Sender<bool>>>,
    pub pending_deep_links: Mutex<Vec<serde_json::Value>>,
}

impl AppState {
    pub fn data_dir(&self, name: &str) -> PathBuf {
        self.caches_dir
            .parent()
            .unwrap_or(&self.profiles_dir)
            .join(name)
    }

    pub async fn create_instance(
        &self,
        request: CreateInstanceRequest,
    ) -> Result<Instance, String> {
        let instance = self
            .instances
            .create(request)
            .await
            .map_err(|e| e.to_string())?;
        let global = self.settings.get().await.map_err(|e| e.to_string())?;
        if global.sandbox_new_instances && mc_launch::sandbox::is_supported() {
            let settings = InstanceSettings {
                sandbox: true,
                ..Default::default()
            };
            self.instances
                .save_settings(instance.id, &settings)
                .await
                .map_err(|e| e.to_string())?;
        }
        Ok(instance)
    }

    pub fn remove_leftovers(&self) {
        let profiles_dir = self.profiles_dir.clone();
        std::thread::spawn(move || {
            let entries = match std::fs::read_dir(profiles_dir) {
                Ok(entries) => entries,
                Err(_) => return,
            };
            for entry in entries.flatten() {
                if entry
                    .file_name()
                    .to_string_lossy()
                    .starts_with(DELETED_PREFIX)
                {
                    let _ = std::fs::remove_dir_all(entry.path());
                }
            }
        });
    }

    pub async fn new(
        database_path: &str,
        resolver_base_dir: PathBuf,
        profiles_dir: PathBuf,
        caches_dir: PathBuf,
    ) -> Result<Self, Box<dyn std::error::Error>> {
        let pool = pretupid_core::storage::create_pool(database_path).await?;
        let instances = InstanceRepository::new(pool.clone());
        instances.init_schema().await?;
        instances.init_mods_schema().await?;

        let settings = SettingsRepository::new(pool.clone());
        settings.init_schema().await?;

        let skins = SkinRepository::new(pool.clone());
        skins.init_schema().await?;

        let resolver = VersionResolver::new(resolver_base_dir);

        let base_dir = caches_dir
            .parent()
            .map(PathBuf::from)
            .unwrap_or_else(|| profiles_dir.clone());
        let skins_dir = base_dir.join("skins");
        let legacy_skins = profiles_dir.join("skins");
        if legacy_skins.is_dir() && !skins_dir.exists() {
            if let Err(err) = std::fs::rename(&legacy_skins, &skins_dir) {
                tracing::warn!("could not migrate skins folder: {err}");
            }
        }
        std::fs::create_dir_all(&skins_dir)?;
        let modrinth = ModrinthClient::new()?;

        Ok(Self {
            pool,
            instances,
            skins,
            settings,
            resolver,
            modrinth,
            profiles_dir,
            caches_dir,
            skins_dir,
            cancel_channels: Mutex::new(HashMap::new()),
            pending_deep_links: Mutex::new(Vec::new()),
        })
    }
}
