<template>
  <section class="snapshots">
    <form class="snapshots__create" @submit.prevent="create">
      <input v-model="label" class="input" maxlength="80" placeholder="Snapshot name" aria-label="Snapshot name" :disabled="busy !== null" />
      <button class="btn" type="submit" :disabled="locked || busy !== null">{{ busy === 'create' ? 'Saving' : 'Take snapshot' }}</button>
    </form>

    <div v-if="loading" class="pixel-loader">
      Loading
      <span class="pixel-loader__dots"><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /></span>
    </div>
    <div v-else-if="error" class="form-error form-error--block">{{ error }}</div>
    <div v-else-if="snapshots.length === 0" class="empty">
      <p class="empty__title">No snapshots yet</p>
      <p class="empty__hint">A snapshot saves this instance's mods, packs and config files. One is taken automatically before updates.</p>
    </div>
    <div v-else class="rows">
      <div v-for="snapshot in snapshots" :key="snapshot.id" class="row snapshots__row">
        <span class="row__text">
          <span class="row__title">{{ snapshot.label }}</span>
          <span class="row__meta">
            {{ formatDateTime(snapshot.created_at) }}, {{ loaderLabel(snapshot.mod_loader) }} {{ snapshot.minecraft_version }}, {{ snapshot.file_count }}
            {{ snapshot.file_count === 1 ? 'file' : 'files' }}
          </span>
          <span v-for="change in changes(snapshot)" :key="change.label" class="snapshots__change">
            <strong>{{ change.label }}</strong> {{ change.titles }}
          </span>
        </span>
        <span class="row__actions">
          <button class="btn btn--secondary btn--small" :disabled="locked || busy !== null" @click="pending = { kind: 'restore', snapshot }">
            {{ busy === snapshot.id ? 'Working' : 'Restore' }}
          </button>
          <button
            class="icon-btn icon-btn--small"
            aria-label="Delete snapshot"
            title="Delete snapshot"
            :disabled="busy !== null"
            @click="pending = { kind: 'delete', snapshot }"
          >
            <AppIcon name="trash" :size="14" />
          </button>
        </span>
      </div>
    </div>

    <ConfirmDialog
      v-if="pending"
      :title="pending.kind === 'restore' ? 'Restore snapshot' : 'Delete snapshot'"
      :message="
        pending.kind === 'restore'
          ? `Return mods, packs and config files to “${pending.snapshot.label}”? The current state is saved as a snapshot first. Worlds are not changed.`
          : `Delete “${pending.snapshot.label}”? This cannot be undone.`
      "
      :confirm-label="pending.kind === 'restore' ? 'Restore snapshot' : 'Delete snapshot'"
      :danger="pending.kind === 'delete'"
      :busy="busy !== null"
      @cancel="pending = null"
      @confirm="confirmPending"
    />
  </section>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import AppIcon from '@/components/AppIcon.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import { createSnapshot, deleteSnapshot, listSnapshots, restoreSnapshot } from '@/api'
import { useNotificationsStore } from '@/stores/notifications'
import type { Instance, SnapshotSummary } from '@/types'
import { formatDateTime, loaderLabel } from '@/utils/format'

const MAX_TITLES = 6

const props = defineProps<{ instanceId: string; locked: boolean }>()
const emit = defineEmits<{ (e: 'updated', instance: Instance): void }>()

const notifications = useNotificationsStore()
const snapshots = ref<SnapshotSummary[]>([])
const loading = ref(true)
const error = ref<string | null>(null)
const label = ref('')
const busy = ref<string | null>(null)
const pending = ref<{ kind: 'restore' | 'delete'; snapshot: SnapshotSummary } | null>(null)

function titles(list: string[]): string {
  const shown = list.slice(0, MAX_TITLES).join(', ')
  return list.length > MAX_TITLES ? `${shown} and ${list.length - MAX_TITLES} more` : shown
}

function changes(snapshot: SnapshotSummary) {
  return [
    { label: 'Added since:', titles: titles(snapshot.added) },
    { label: 'Removed since:', titles: titles(snapshot.removed) },
    { label: 'Changed since:', titles: titles(snapshot.changed) }
  ].filter((change) => change.titles)
}

async function load() {
  const id = props.instanceId
  try {
    const result = await listSnapshots(id)
    if (id !== props.instanceId) return
    snapshots.value = result
    error.value = null
  } catch (e) {
    if (id === props.instanceId) error.value = String(e)
  } finally {
    if (id === props.instanceId) loading.value = false
  }
}

async function create() {
  busy.value = 'create'
  try {
    await createSnapshot(props.instanceId, label.value)
    label.value = ''
    await load()
  } catch (e) {
    notifications.notifyError('Could not take the snapshot', String(e))
  } finally {
    busy.value = null
  }
}

async function confirmPending() {
  const target = pending.value
  if (!target) return
  busy.value = target.snapshot.id
  try {
    if (target.kind === 'restore') {
      emit('updated', await restoreSnapshot(props.instanceId, target.snapshot.id))
      notifications.notifySuccess('Snapshot restored', target.snapshot.label)
    } else {
      await deleteSnapshot(props.instanceId, target.snapshot.id)
    }
  } catch (e) {
    notifications.notifyError(target.kind === 'restore' ? 'Could not restore the snapshot' : 'Could not delete the snapshot', String(e))
  } finally {
    busy.value = null
    pending.value = null
    await load()
  }
}

watch(
  () => props.instanceId,
  () => {
    loading.value = true
    load()
  },
  { immediate: true }
)
</script>

<style scoped>
.snapshots {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.snapshots__create {
  display: flex;
  gap: 0.6rem;
  max-width: 520px;
}

.snapshots__row {
  align-items: flex-start;
}

.snapshots__change {
  font-size: 0.85rem;
  color: var(--text-secondary);
}
</style>
