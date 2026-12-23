export interface LauncherDownload {
  id: VisitorPlatform
  label: string
  url: string
}

const DOWNLOADS: LauncherDownload[] = [
  { id: 'windows', label: platformLabel('windows'), url: '/api/download/launcher/windows' },
  { id: 'macos', label: platformLabel('macos'), url: '/api/download/launcher/macos?variant=arm64' },
  { id: 'linux', label: platformLabel('linux'), url: '/api/download/launcher/linux?variant=appimage' }
]

export function useLauncherDownloads() {
  const { platform } = useVisitorPlatform()
  const primary = computed(() => DOWNLOADS.find((download) => download.id === platform.value) ?? DOWNLOADS[0]!)
  const others = computed(() => DOWNLOADS.filter((download) => download.id !== primary.value.id))
  return { primary, others }
}
