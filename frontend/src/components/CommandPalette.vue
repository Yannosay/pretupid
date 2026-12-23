<template>
  <div class="modal-overlay palette-overlay" v-backdrop-close="() => emit('close')">
    <div class="modal command" role="dialog" aria-modal="true" aria-label="Search">
      <div class="command__field">
        <AppIcon name="search" :size="18" />
        <input
          ref="field"
          v-model="query"
          class="command__input"
          type="text"
          placeholder="Search instances, pages and actions"
          role="combobox"
          aria-expanded="true"
          aria-controls="command-results"
          :aria-activedescendant="results.length ? `command-${selected}` : undefined"
          @keydown="onKeydown"
        />
      </div>
      <ul v-if="results.length" id="command-results" ref="list" class="command__results" role="listbox">
        <li
          v-for="(entry, index) in results"
          :id="`command-${index}`"
          :key="entry.id"
          class="command__result"
          :class="{ 'command__result--selected': index === selected }"
          role="option"
          :aria-selected="index === selected"
          @pointermove="selected = index"
          @click="run(entry)"
        >
          <InstanceIcon v-if="entry.instance" :instance="entry.instance" :size="26" />
          <AppIcon v-else :name="entry.icon ?? 'command'" :size="18" class="command__icon" />
          <span class="command__label">{{ entry.label }}</span>
          <span class="command__detail">{{ entry.detail }}</span>
        </li>
      </ul>
      <p v-else class="command__empty">No results for “{{ query.trim() }}”</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { vBackdropClose } from '@ui/backdropClose'
import AppIcon, { type IconName } from '@/components/AppIcon.vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import { useEscapeKey } from '@/composables/useEscapeKey'
import { useInstanceStore } from '@/stores/instances'
import { useLaunchStore } from '@/stores/launch'
import { useNotificationsStore } from '@/stores/notifications'
import { useSettingsStore } from '@/stores/settings'
import type { Instance } from '@/types'

interface Command {
  id: string
  label: string
  detail: string
  icon?: IconName
  instance?: Instance
  action: () => unknown
}

const MAX_RESULTS = 40

const emit = defineEmits<{ (e: 'close'): void; (e: 'open-settings'): void }>()

const router = useRouter()
const instanceStore = useInstanceStore()
const launchStore = useLaunchStore()
const notifications = useNotificationsStore()
const settingsStore = useSettingsStore()

const query = ref('')
const selected = ref(0)
const field = ref<HTMLInputElement | null>(null)
const list = ref<HTMLElement | null>(null)

const pages: Command[] = (
  [
    ['/', 'Home', 'home'],
    ['/library', 'Library', 'library'],
    ['/browse?type=mod', 'Browse mods', 'puzzle'],
    ['/browse?type=modpack', 'Browse modpacks', 'box'],
    ['/browse?type=resourcepack', 'Browse resource packs', 'image'],
    ['/browse?type=shader', 'Browse shaders', 'sparkle'],
    ['/servers', 'Servers', 'server'],
    ['/screenshots', 'Screenshots', 'image'],
    ['/profile', 'Skins', 'user']
  ] as [string, string, IconName][]
).map(([to, label, icon]) => ({ id: to, label, detail: 'Page', icon, action: () => router.push(to) }))

const actions = computed<Command[]>(() => [
  { id: 'new', label: 'New instance', detail: 'Action', icon: 'plus', action: () => router.push('/library?new=1') },
  { id: 'settings', label: 'Settings', detail: 'Ctrl ,', icon: 'settings', action: () => emit('open-settings') },
  {
    id: 'theme',
    label: settingsStore.settings.theme === 'dark' ? 'Switch to the light theme' : 'Switch to the dark theme',
    detail: 'Action',
    icon: 'palette',
    action: () => settingsStore.setTheme(settingsStore.settings.theme === 'dark' ? 'light' : 'dark')
  }
])

async function play(instance: Instance) {
  try {
    await launchStore.play(instance.id)
  } catch (e) {
    notifications.notifyError('Could not start the game', String(e))
  }
}

const commands = computed<Command[]>(() => [
  ...instanceStore.recent.flatMap((instance) => [
    { id: `play-${instance.id}`, label: `Play ${instance.name}`, detail: instance.minecraft_version, instance, action: () => play(instance) },
    {
      id: `open-${instance.id}`,
      label: `Manage ${instance.name}`,
      detail: instance.minecraft_version,
      instance,
      action: () => router.push({ name: 'instance-detail', params: { id: instance.id } })
    }
  ]),
  ...pages,
  ...actions.value
])

const results = computed(() => {
  const words = query.value.toLowerCase().split(/\s+/).filter(Boolean)
  if (!words.length) {
    const recent = instanceStore.recent.slice(0, 4).map((i) => `play-${i.id}`)
    return commands.value.filter((c) => !c.instance || recent.includes(c.id))
  }
  return commands.value
    .filter((c) => {
      const text = `${c.label} ${c.detail}`.toLowerCase()
      return words.every((word) => text.includes(word))
    })
    .slice(0, MAX_RESULTS)
})

function run(command: Command) {
  emit('close')
  void command.action()
}

function onKeydown(event: KeyboardEvent) {
  const count = results.value.length
  if (event.key === 'Enter') {
    event.preventDefault()
    if (count) run(results.value[selected.value])
  } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    if (count) selected.value = (selected.value + (event.key === 'ArrowDown' ? 1 : count - 1)) % count
    nextTick(() => list.value?.children[selected.value]?.scrollIntoView({ block: 'nearest' }))
  }
}

watch(query, () => (selected.value = 0))
useEscapeKey(() => true, () => emit('close'))
onMounted(() => field.value?.focus())
</script>

<style scoped lang="scss">
.palette-overlay {
  align-items: flex-start;
  padding-top: 14vh;
}

.command {
  max-width: 580px;
}

.command__field {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0 1rem;
  color: var(--text-secondary);
  border-bottom: 1px solid var(--border-color);
}

.command__input {
  flex: 1;
  padding: 0.95rem 0;
  font-size: 1.02rem;
  color: var(--text-primary);
  background: none;
  border: none;
  outline: none;

  &::placeholder {
    color: var(--text-dim);
  }
}

.command__results {
  max-height: 46vh;
  padding: 0.4rem;
  overflow-y: auto;
}

.command__result {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  min-height: 2.5rem;
  padding: 0.35rem 0.65rem;
  border-radius: calc(var(--edge-radius) * 0.7);
  cursor: pointer;
}

.command__result--selected {
  background-color: var(--surface-hover);
}

.command__icon {
  width: 26px;
  color: var(--text-secondary);
}

.command__label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.command__detail,
.command__empty {
  font-size: 0.85rem;
  color: var(--text-dim);
}

.command__empty {
  padding: 1.25rem;
}
</style>
