import { computed } from 'vue'
import { useSettingsStore } from '@/stores/settings'

export function useTransition() {
  const store = useSettingsStore()
  return computed(() => (store.settings.motion === 'reduced' ? 'none' : store.settings.transition))
}
