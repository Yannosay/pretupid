export interface LauncherDownload {
  id: VisitorPlatform
  label: string
  page: string
}

const DOWNLOADS: LauncherDownload[] = [
  { id: 'windows', label: platformLabel('windows'), page: '/download#windows' },
  { id: 'macos', label: platformLabel('macos'), page: '/download#macos' },
  { id: 'linux', label: platformLabel('linux'), page: '/download#linux' }
]

export function useLauncherDownloads() {
  const { platform } = useVisitorPlatform()
  const primary = computed(() => DOWNLOADS.find((download) => download.id === platform.value) ?? DOWNLOADS[0]!)
  const others = computed(() => DOWNLOADS.filter((download) => download.id !== primary.value.id))
  return { primary, others }
}
