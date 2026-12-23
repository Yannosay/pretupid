<template>
  <footer class="dock" :class="{ 'dock--center': home }" aria-label="Quick play">
    <div class="dock__slots" role="group" aria-label="Hotbar">
      <button
        v-for="(instance, index) in hotbar.slots"
        :key="index"
        class="dock__slot"
        :class="{
          'dock__slot--selected': instance && instance.id === hotbar.selected?.id,
          'dock__slot--target': dropTarget === index,
          'dock__slot--empty': !instance
        }"
        :draggable="!!instance"
        :title="instance ? `${instance.name} (${index + 1})` : 'New instance'"
        :aria-label="instance ? `Select ${instance.name}` : 'New instance'"
        :aria-pressed="instance ? instance.id === hotbar.selected?.id : undefined"
        @click="activate(instance)"
        @dragstart="startDrag($event, index)"
        @dragover="overSlot($event, index)"
        @dragleave="dropTarget = null"
        @drop="dropOn($event, index)"
        @dragend="endDrag"
      >
        <InstanceIcon v-if="instance" :instance="instance" :size="38" class="dock__icon" />
        <AppIcon v-else name="plus" :size="14" />
        <span v-if="instance && isRunning(instance.id)" class="dock__running" />
      </button>
    </div>

    <template v-if="hotbar.selected && !home">
      <RouterLink :to="{ name: 'instance-detail', params: { id: hotbar.selected.id } }" class="dock__info" :title="`Manage ${hotbar.selected.name}`">
        <span class="dock__name">{{ hotbar.selected.name }}</span>
        <span class="dock__meta">{{ status }}</span>
      </RouterLink>
      <PlayButton :instance-id="hotbar.selected.id" size="large" class="dock__play" />
    </template>
    <div v-if="percent > 0" class="dock__progress" aria-hidden="true"><span :style="{ width: `${percent}%` }" /></div>
  </footer>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import PlayButton from '@/components/PlayButton.vue'
import { useHotbarStore } from '@/stores/hotbar'
import { useLaunchStore } from '@/stores/launch'
import type { Instance } from '@/types'
import { loaderLabel } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const home = computed(() => route.name === 'home')
const hotbar = useHotbarStore()
const launchStore = useLaunchStore()

const dragged = ref<number | null>(null)
const dropTarget = ref<number | null>(null)

const launch = computed(() => (hotbar.selected ? launchStore.getState(hotbar.selected.id) : null))
const percent = computed(() => (launch.value?.busy && !launch.value.running ? launch.value.overall?.percent ?? 0 : 0))

const status = computed(() => {
  const state = launch.value
  if (state?.running) return 'Running'
  if (state?.busy) return state.overall?.stage ?? state.progress?.message ?? 'Starting'
  return hotbar.selected ? `${loaderLabel(hotbar.selected.mod_loader)} ${hotbar.selected.minecraft_version}` : ''
})

function isRunning(id: string): boolean {
  return launchStore.states[id]?.running ?? false
}

function activate(instance: Instance | null) {
  if (!instance) {
    router.push('/library?new=1')
    return
  }
  if (instance.id === hotbar.selected?.id) {
    router.push({ name: 'instance-detail', params: { id: instance.id } })
    return
  }
  hotbar.select(instance.id)
}

function startDrag(event: DragEvent, index: number) {
  dragged.value = index
  if (event.dataTransfer) event.dataTransfer.effectAllowed = 'move'
}

function overSlot(event: DragEvent, index: number) {
  if (dragged.value === null) return
  event.preventDefault()
  dropTarget.value = index
}

function dropOn(event: DragEvent, index: number) {
  if (dragged.value === null) return
  event.preventDefault()
  hotbar.swap(dragged.value, index)
  endDrag()
}

function endDrag() {
  dragged.value = null
  dropTarget.value = null
}

function onKeydown(event: KeyboardEvent) {
  if (event.ctrlKey || event.metaKey || event.altKey || event.shiftKey || !/^[1-9]$/.test(event.key)) return
  const target = event.target as HTMLElement | null
  if (target?.closest('input, textarea, select, [contenteditable]') || document.querySelector('.modal-overlay')) return
  const instance = hotbar.slots[Number(event.key) - 1]
  if (instance) hotbar.select(instance.id)
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<style scoped lang="scss">
.dock {
  position: relative;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: 1.1rem;
  padding: 0.6rem 1.25rem;
  background-color: var(--bg-secondary);
  box-shadow: inset 0 2px 0 var(--border-color);
}

.dock--center {
  justify-content: center;
}

.dock__slots {
  display: flex;
  flex-shrink: 0;
  gap: 2px;
  padding: 3px;
  background-color: var(--well-bg);
  border-radius: var(--edge-radius);
  box-shadow: var(--well);
}

.dock__slot {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  color: var(--text-dim);
  background-color: var(--bg-tertiary);
  border-radius: calc(var(--edge-radius) * 0.7);

  &:hover {
    background-color: var(--surface-hover);
  }

  &:focus-visible {
    z-index: 2;
    outline: 2px solid var(--accent);
    outline-offset: 1px;
  }
}

.dock__slot--empty {
  background-color: color-mix(in srgb, var(--bg-tertiary) 38%, transparent);

  .app-icon {
    opacity: 0;
  }

  &:hover .app-icon,
  &:focus-visible .app-icon {
    opacity: 1;
  }
}

.dock__slot--selected {
  z-index: 1;
  background-color: var(--surface-hover);
  box-shadow: 0 0 0 3px var(--text-primary);
}

.dock__slot--target {
  background-color: var(--accent);
}

.dock__icon {
  pointer-events: none;
}

.dock__running {
  position: absolute;
  right: 3px;
  bottom: 3px;
  width: 10px;
  height: 10px;
  background-color: var(--success);
  box-shadow: 0 0 0 2px var(--bg-secondary);
}

.dock__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: flex-end;
  min-width: 0;
  text-align: right;

  &:hover .dock__name {
    text-decoration: underline;
    text-underline-offset: 3px;
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 3px;
  }
}

.dock__name {
  max-width: 100%;
  overflow: hidden;
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.dock__meta {
  max-width: 100%;
  overflow: hidden;
  font-size: 0.85rem;
  color: var(--text-secondary);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.dock__play {
  flex-shrink: 0;
  min-width: 9.5rem;
}

.dock__progress {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  height: 4px;
  background-color: var(--well-bg);

  span {
    display: block;
    height: 100%;
    background-color: var(--accent);
    transition: width var(--transition-normal);
  }
}

@media (max-width: 860px) {
  .dock__info {
    display: none;
  }

  .dock__play {
    margin-left: auto;
    min-width: 0;
  }
}
</style>
