import { defineStore } from 'pinia'
import { computed, ref, watch } from 'vue'
import { useInstanceStore } from '@/stores/instances'
import type { Instance } from '@/types'

export const HOTBAR_SIZE = 9

const STORAGE_KEY = 'pretupid-hotbar'
const SELECTED_KEY = 'pretupid-home-instance'

interface HotbarState {
  slots: (string | null)[]
  seen: string[]
}

function emptyState(): HotbarState {
  return { slots: Array(HOTBAR_SIZE).fill(null), seen: [] }
}

function readState(): HotbarState {
  try {
    const raw = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null') as Partial<HotbarState> | null
    if (!raw || !Array.isArray(raw.slots) || !Array.isArray(raw.seen)) return emptyState()
    const used = new Set<string>()
    const slots = Array.from({ length: HOTBAR_SIZE }, (_, index) => {
      const id = raw.slots?.[index]
      if (typeof id !== 'string' || used.has(id)) return null
      used.add(id)
      return id
    })
    return { slots, seen: raw.seen.filter((id): id is string => typeof id === 'string') }
  } catch {
    return emptyState()
  }
}

function readSelected(): string | null {
  try {
    return localStorage.getItem(SELECTED_KEY)
  } catch {
    return null
  }
}

function save(key: string, value: string) {
  try {
    localStorage.setItem(key, value)
  } catch {
    void 0
  }
}

export const useHotbarStore = defineStore('hotbar', () => {
  const instanceStore = useInstanceStore()
  const state = ref<HotbarState>(readState())
  const selectedId = ref<string | null>(readSelected())

  const slots = computed<(Instance | null)[]>(() => state.value.slots.map((id) => (id ? instanceStore.byId(id) ?? null : null)))
  const selected = computed<Instance | null>(
    () => (selectedId.value ? instanceStore.byId(selectedId.value) : undefined) ?? instanceStore.recent[0] ?? null
  )

  function commit(next: HotbarState) {
    state.value = next
    save(STORAGE_KEY, JSON.stringify(next))
  }

  function reconcile() {
    if (!instanceStore.loaded) return
    const known = new Set(instanceStore.instances.map((instance) => instance.id))
    const next = state.value.slots.map((id) => (id && known.has(id) ? id : null))
    const seen = state.value.seen.filter((id) => known.has(id))
    for (const instance of instanceStore.recent) {
      if (seen.includes(instance.id)) continue
      seen.push(instance.id)
      const free = next.indexOf(null)
      if (free >= 0 && !next.includes(instance.id)) next[free] = instance.id
    }
    const unchanged = seen.length === state.value.seen.length && next.every((id, index) => id === state.value.slots[index])
    if (!unchanged) commit({ slots: next, seen })
  }

  function select(id: string) {
    selectedId.value = id
    save(SELECTED_KEY, id)
  }

  function has(id: string): boolean {
    return state.value.slots.includes(id)
  }

  function swap(from: number, to: number) {
    if (from === to || !(from in state.value.slots) || !(to in state.value.slots)) return
    const next = [...state.value.slots]
    ;[next[from], next[to]] = [next[to], next[from]]
    commit({ ...state.value, slots: next })
  }

  function add(id: string) {
    if (has(id)) return
    const next = [...state.value.slots]
    const free = next.indexOf(null)
    next[free >= 0 ? free : HOTBAR_SIZE - 1] = id
    commit({ ...state.value, slots: next })
  }

  function remove(id: string) {
    commit({ ...state.value, slots: state.value.slots.map((entry) => (entry === id ? null : entry)) })
  }

  watch(() => [instanceStore.loaded, instanceStore.instances] as const, reconcile, { immediate: true })

  return { slots, selected, select, has, swap, add, remove }
})
