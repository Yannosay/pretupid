import { ref, watch, type Ref } from 'vue'
import { readBackgroundImage } from '@/api'
import { useSettingsStore } from '@/stores/settings'

const url = ref<string | null>(null)
let loadedPath: string | null = null
let watching = false

async function load(path: string | null) {
  if (path === loadedPath) return
  loadedPath = path
  let next: string | null = null
  if (path) {
    try {
      next = URL.createObjectURL(new Blob([await readBackgroundImage(path)]))
    } catch (error) {
      console.error('[pretupid] background image failed to load:', error)
    }
  }
  if (path !== loadedPath) {
    if (next) URL.revokeObjectURL(next)
    return
  }
  if (url.value) URL.revokeObjectURL(url.value)
  url.value = next
}

export function useBackgroundImage(): Ref<string | null> {
  if (!watching) {
    watching = true
    const store = useSettingsStore()
    watch(() => (store.settings.background === 'image' ? store.settings.backgroundImage : null), load, { immediate: true })
  }
  return url
}
