<template>
  <div class="view">
    <header class="page-header">
      <h1 class="page-header__title">Screenshots</h1>
      <div v-if="instances.length > 1" class="page-header__actions">
        <select v-model="instanceId" class="input" aria-label="Instance">
          <option value="">All instances</option>
          <option v-for="entry in instances" :key="entry.id" :value="entry.id">{{ entry.name }}</option>
        </select>
      </div>
    </header>

    <div v-if="loading" class="pixel-loader">
      Loading
      <span class="pixel-loader__dots"><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /></span>
    </div>
    <div v-else-if="error" class="form-error form-error--block">{{ error }}</div>
    <div v-else-if="shots.length === 0" class="empty empty--centered">
      <p class="empty__title">No screenshots yet</p>
      <p class="empty__hint">Press F2 in Minecraft to take one. Pictures from every instance appear here.</p>
    </div>
    <div v-else class="shots">
      <button v-for="(shot, index) in visible.slice(0, limit)" :key="keyOf(shot)" class="shots__item" @click="current = index">
        <ScreenshotImage :shot="shot" class="shots__image" />
        <span class="shots__caption">
          <span class="shots__name">{{ shot.instance_name }}</span>
          <span>{{ formatDate(shot.taken_at) }}</span>
        </span>
      </button>
    </div>
    <button v-if="visible.length > limit" class="btn btn--secondary shots__more" @click="limit += PAGE">Show more</button>

    <div v-if="active" class="modal-overlay viewer" role="dialog" aria-modal="true" :aria-label="active.file_name" v-backdrop-close="close">
      <div class="viewer__frame">
        <ScreenshotImage :key="keyOf(active)" :shot="active" eager class="viewer__image" />
        <div class="viewer__bar">
          <span class="row__text">
            <span class="row__title">{{ active.instance_name }}</span>
            <span class="row__meta">{{ formatDateTime(active.taken_at) }}, {{ formatBytes(active.size_bytes) }}</span>
          </span>
          <button class="icon-btn" aria-label="Previous" title="Previous" :disabled="current === 0" @click="step(-1)"><AppIcon name="back" :size="16" /></button>
          <button class="icon-btn" aria-label="Next" title="Next" :disabled="current === visible.length - 1" @click="step(1)">
            <AppIcon name="back" :size="16" class="viewer__next" />
          </button>
          <button class="btn btn--secondary btn--small" @click="copy(active)">Copy</button>
          <button class="btn btn--secondary btn--small" @click="openFolder(active)">Open folder</button>
          <button class="btn btn--danger btn--small" @click="pendingDelete = active">Delete</button>
          <button class="icon-btn" aria-label="Close" title="Close" @click="close"><AppIcon name="x" :size="16" /></button>
        </div>
      </div>
    </div>

    <ConfirmDialog
      v-if="pendingDelete"
      title="Delete screenshot"
      :message="`Delete ${pendingDelete.file_name}? This cannot be undone.`"
      confirm-label="Delete screenshot"
      danger
      :busy="deleting"
      @cancel="pendingDelete = null"
      @confirm="remove"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { vBackdropClose } from '@ui/backdropClose'
import AppIcon from '@/components/AppIcon.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ScreenshotImage from '@/components/ScreenshotImage.vue'
import { deleteScreenshot, listScreenshots, openInstanceFolder, readScreenshot } from '@/api'
import { useEscapeKey } from '@/composables/useEscapeKey'
import { useNotificationsStore } from '@/stores/notifications'
import type { Screenshot } from '@/types'
import { formatBytes, formatDate, formatDateTime } from '@/utils/format'

const PAGE = 60

const notifications = useNotificationsStore()
const shots = ref<Screenshot[]>([])
const loading = ref(true)
const error = ref<string | null>(null)
const instanceId = ref('')
const limit = ref(PAGE)
const current = ref<number | null>(null)
const pendingDelete = ref<Screenshot | null>(null)
const deleting = ref(false)

const instances = computed(() => [...new Map(shots.value.map((s) => [s.instance_id, s.instance_name]))].map(([id, name]) => ({ id, name })))
const visible = computed(() => (instanceId.value ? shots.value.filter((s) => s.instance_id === instanceId.value) : shots.value))
const active = computed(() => (current.value === null ? null : (visible.value[current.value] ?? null)))

const keyOf = (shot: Screenshot) => `${shot.instance_id}/${shot.file_name}`

function close() {
  current.value = null
}

function step(offset: number) {
  if (current.value === null) return
  current.value = Math.min(visible.value.length - 1, Math.max(0, current.value + offset))
}

async function copy(shot: Screenshot) {
  try {
    const blob = new Blob([await readScreenshot(shot.instance_id, shot.file_name)], { type: 'image/png' })
    await navigator.clipboard.write([new ClipboardItem({ 'image/png': blob })])
    notifications.notifySuccess('Copied', 'The screenshot is on your clipboard.')
  } catch (e) {
    notifications.notifyError('Could not copy the screenshot', String(e))
  }
}

async function openFolder(shot: Screenshot) {
  try {
    await openInstanceFolder(shot.instance_id, 'screenshots')
  } catch (e) {
    notifications.notifyError('Could not open folder', String(e))
  }
}

async function remove() {
  const shot = pendingDelete.value
  if (!shot) return
  deleting.value = true
  try {
    await deleteScreenshot(shot.instance_id, shot.file_name)
    shots.value = shots.value.filter((s) => s !== shot)
    if (current.value !== null) current.value = visible.value.length ? Math.min(current.value, visible.value.length - 1) : null
  } catch (e) {
    notifications.notifyError('Could not delete the screenshot', String(e))
  } finally {
    deleting.value = false
    pendingDelete.value = null
  }
}

function onKeydown(event: KeyboardEvent) {
  if (current.value === null || pendingDelete.value) return
  if (event.key === 'ArrowLeft') step(-1)
  else if (event.key === 'ArrowRight') step(1)
}

watch(instanceId, () => {
  limit.value = PAGE
  current.value = null
})

useEscapeKey(() => current.value !== null && !pendingDelete.value, close)

onMounted(async () => {
  window.addEventListener('keydown', onKeydown)
  try {
    shots.value = await listScreenshots()
  } catch (e) {
    error.value = String(e)
  } finally {
    loading.value = false
  }
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<style scoped lang="scss">
.view {
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.shots {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 1rem;
}

.shots__item {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  text-align: left;

  &:hover .shots__image {
    border-color: var(--border-strong);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 3px;
  }
}

.shots__image {
  width: 100%;
  aspect-ratio: 16 / 9;
  object-fit: cover;
  background-color: var(--bg-tertiary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
}

.shots__caption {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  font-size: 0.85rem;
  color: var(--text-secondary);
}

.shots__name {
  overflow: hidden;
  color: var(--text-primary);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.shots__more {
  align-self: center;
}

.viewer__frame {
  display: flex;
  flex-direction: column;
  width: min(1200px, 100%);
  overflow: hidden;
  background-color: var(--bg-secondary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
}

.viewer__image {
  width: 100%;
  height: min(72vh, 680px);
  object-fit: contain;
  background-color: #000000;
}

.viewer__bar {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.75rem 1rem;
}

.viewer__next {
  transform: scaleX(-1);
}
</style>
