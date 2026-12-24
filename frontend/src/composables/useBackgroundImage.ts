import { effectScope, ref, watch, type Ref } from 'vue'
import { readBackgroundImage } from '@/api'
import { useNotificationsStore } from '@/stores/notifications'
import { useSettingsStore } from '@/stores/settings'

const url = ref<string | null>(null)
let requested: string | null = null
let generation = 0
let watching = false

async function decode(path: string): Promise<string> {
  const source = URL.createObjectURL(new Blob([await readBackgroundImage(path)]))
  const image = new Image()
  image.src = source
  try {
    await image.decode()
    return source
  } catch {
    URL.revokeObjectURL(source)
    throw new Error('This file is not a picture the launcher can show.')
  }
}

export async function loadBackgroundImage(path: string | null, force = false) {
  if (path === requested && !force) return
  requested = path
  const current = ++generation
  let next: string | null = null
  if (path) {
    try {
      next = await decode(path)
    } catch (error) {
      if (current === generation) {
        const message = error instanceof Error ? error.message : String(error)
        useNotificationsStore().notifyError('Header image not loaded', message)
      }
    }
  }
  if (current !== generation) {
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
    effectScope(true).run(() => {
      watch(
        () => (store.settings.background === 'image' ? store.settings.backgroundImage : null),
        (path) => void loadBackgroundImage(path),
        { immediate: true }
      )
    })
  }
  return url
}
