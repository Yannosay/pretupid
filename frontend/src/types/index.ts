export interface Instance {
  id: string
  name: string
  description: string
  minecraft_version: string
  mod_loader: 'vanilla' | 'forge' | 'fabric' | 'quilt' | 'neoforge' | 'modrinth'
  loader_version: string | null
  folder_name?: string
  created_at: string
  updated_at: string
  last_played: string | null
  playtime_seconds: number
  icon_url: string | null
  group_name: string | null
  icon_style?: string | null
}

export interface UpdateInstanceRequest {
  name?: string | null
  description?: string | null
  minecraft_version?: string | null
  mod_loader?: Instance['mod_loader'] | null
  loader_version?: string | null
  icon_url?: string | null
  group_name?: string | null
  icon_style?: string | null
}

export interface InstanceSettings {
  memory_min_mb: number
  memory_max_mb: number
  resolution_width: number
  resolution_height: number
  fullscreen: boolean
  java_path: string | null
  extra_jvm_args: string[]
  extra_game_args: string[]
  quick_play_server: string | null
  sandbox: boolean
  sandbox_network: boolean
  sandbox_lan: boolean
}

export interface VersionEntry {
  id: string
  type: string
  url: string
  time: string
  release_time: string
  sha1: string
}

export interface LaunchSettings {
  memory_min_mb: number
  memory_max_mb: number
  resolution_width: number
  resolution_height: number
  fullscreen: boolean
  java_path: string | null
  auto_install_java: boolean
  extra_jvm_args: string[]
  extra_game_args: string[]
}

export interface LaunchProgress {
  instance_id: string
  current: number
  total: number
  message: string
}

export interface LaunchLog {
  instance_id: string
  line: string
}

export interface LaunchStarted {
  instance_id: string
  pid: number
}

export interface LaunchExited {
  instance_id: string
  code: number | null
}

export interface CreateInstanceRequest {
  name: string
  description: string
  minecraft_version: string
  mod_loader: 'vanilla' | 'forge' | 'fabric' | 'quilt' | 'neoforge' | 'modrinth'
  loader_version: string | null
}

export interface GlobalSettings {
  default_java_path: string | null
  auto_install_java: boolean
  show_snapshots: boolean
  auto_update_enabled: boolean
  hide_while_playing: boolean
  backup_worlds: boolean
  sandbox_new_instances: boolean
}

export interface World {
  folder: string
  name: string
  game_mode: string
  hardcore: boolean
  version: string | null
  last_played: string | null
  size_bytes: number
}

export interface WorldBackup {
  file_name: string
  world: string
  created_at: string
  size_bytes: number
  automatic: boolean
}

export interface StorageEntry {
  label: string
  size_bytes: number
}

export interface WorldOverview {
  worlds: World[]
  backups: WorldBackup[]
}

export interface SnapshotSummary {
  id: string
  label: string
  automatic: boolean
  created_at: string
  minecraft_version: string
  mod_loader: string
  added: string[]
  removed: string[]
  changed: string[]
  file_count: number
}

export interface HealthIssue {
  kind: 'damaged' | 'duplicate' | 'loader' | 'conflict' | 'missing'
  message: string
  mod_ids: string[]
  search: string | null
}

export interface HealthReport {
  checked: number
  issues: HealthIssue[]
}

export interface CrashFinderState {
  phase: 'idle' | 'testing' | 'found' | 'inconclusive'
  round: number
  rounds_left: number
  active: number
  suspects: { id: string; title: string; icon_url: string | null }[]
}

export interface Screenshot {
  instance_id: string
  instance_name: string
  file_name: string
  taken_at: string
  size_bytes: number
}

export interface PlaySession {
  instance_id: string
  started_at: string
  seconds: number
}

export interface ServerStatus {
  online: boolean
  players: number
  max_players: number
  version: string
  motd: string
  latency_ms: number
  icon: string | null
}

export interface ForeignInstance {
  key: string
  launcher: string
  name: string
  minecraft_version: string
  mod_loader: string
  loader_version: string | null
}

export interface ModrinthSearchResult {
  project_id: string
  project_type: 'mod' | 'modpack' | 'resourcepack' | 'shader' | string
  slug: string
  author: string
  title: string
  description: string
  categories: string[]
  display_categories: string[]
  versions: string[]
  downloads: number
  follows: number
  icon_url: string | null
  date_created: string
  date_modified: string
  latest_version: string | null
  license: string
  client_side: 'required' | 'optional' | 'unsupported' | 'unknown' | string
  server_side: 'required' | 'optional' | 'unsupported' | 'unknown' | string
  gallery: string[]
  featured_gallery: string | null
  color: number | null
}

export interface ModrinthSearchResponse {
  hits: ModrinthSearchResult[]
  offset: number
  limit: number
  total_hits: number
}

export interface ModrinthProject {
  id: string
  slug: string | null
  project_type: 'mod' | 'modpack' | 'resourcepack' | 'shader' | string
  team: string
  title: string
  description: string
  body: string
  published: string
  updated: string
  approved: string | null
  status: string
  moderator_message: string | null
  license: { id: string; name: string; url: string | null } | null
  downloads: number
  followers: number
  categories: string[]
  additional_categories: string[]
  versions: string[]
  icon_url: string | null
  issues_url: string | null
  source_url: string | null
  wiki_url: string | null
  discord_url: string | null
  donation_urls: { id: string; platform: string; url: string }[]
  gallery: string[]
  featured_gallery: string | null
  color: number | null
  client_side: 'required' | 'optional' | 'unsupported' | 'unknown' | string
  server_side: 'required' | 'optional' | 'unsupported' | 'unknown' | string
}

export interface ModrinthVersion {
  id: string
  project_id: string
  author_id: string
  featured: boolean
  name: string
  version_number: string
  changelog: string | null
  changelog_url: string | null
  date_published: string
  downloads: number
  version_type: 'release' | 'beta' | 'alpha' | string
  status: string
  requested_status: string | null
  files: {
    hashes: { sha1: string; sha512: string }
    url: string
    filename: string
    primary: boolean
    size: number
    file_type: string | null
  }[]
  dependencies: {
    version_id: string | null
    project_id: string | null
    file_name: string | null
    dependency_type: string
  }[]
  game_versions: string[]
  loaders: string[]
}

export interface ModrinthCategory {
  name: string
  project_type: string
  icon: string
  header: string
}

export interface ModrinthLoader {
  name: string
  icon: string
  supported_project_types: string[]
}

export interface ModrinthGameVersion {
  version: string
  version_type: string
  date: string
  major: boolean
}

export interface InstanceMod {
  id: string
  instance_id: string
  project_id: string
  project_type: string
  title: string
  icon_url: string | null
  version_id: string | null
  version_name: string | null
  file_url: string | null
  file_name: string | null
  created_at: string
  enabled: boolean
  sha1: string | null
}

export interface LoaderVersion {
  version: string
  stable: boolean
  recommended: boolean
  latest: boolean
}

export interface PretupidClientStatus {
  supported: boolean
  installed: boolean
  enabled: boolean
  mod_id: string | null
  version_name: string | null
  latest_version: string | null
}

export interface InstallResult {
  installed: InstanceMod[]
  warnings: string[]
}

export interface ModUpdate {
  mod_id: string
  title: string
  icon_url: string | null
  current_version: string | null
  new_version_id: string
  new_version_name: string
}

export interface SystemInfo {
  total_memory_mb: number
  recommended_memory_mb: number
  cpu_threads: number
  os: string
}

export interface CrashHint {
  title: string
  detail: string
}

export interface CrashInfo {
  instance_id: string
  code: number | null
  hints: CrashHint[]
  crash_report: string | null
  message: string | null
}

export * from './profile'
