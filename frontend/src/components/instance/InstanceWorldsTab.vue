<template>
  <section class="worlds">
    <div v-if="loading" class="pixel-loader">
      Loading
      <span class="pixel-loader__dots"><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /></span>
    </div>
    <div v-else-if="error" class="form-error form-error--block">{{ error }}</div>
    <template v-else>
      <div class="worlds__part">
        <header class="worlds__header">
          <h2 class="worlds__title">Worlds</h2>
          <button class="btn btn--ghost btn--small" @click="openSaves"><AppIcon name="folder" :size="14" />Open folder</button>
        </header>
        <div v-if="overview.worlds.length" class="rows">
          <div v-for="world in overview.worlds" :key="world.folder" class="row">
            <span class="row__text">
              <span class="row__title">{{ world.name }}</span>
              <span class="row__meta">
                {{ world.hardcore ? 'Hardcore' : world.game_mode }}<template v-if="world.version">, Minecraft {{ world.version }}</template>, {{ formatBytes(world.size_bytes) }}
              </span>
            </span>
            <span class="row__aside">{{ formatRelative(world.last_played) }}</span>
            <button class="btn btn--secondary btn--small" :disabled="locked || busy !== null" @click="backUp(world.folder, world.name)">
              {{ busy === world.folder ? 'Backing up' : 'Back up' }}
            </button>
          </div>
        </div>
        <div v-else class="empty">
          <p class="empty__title">No worlds yet</p>
          <p class="empty__hint">Singleplayer worlds you create in this instance are listed here.</p>
        </div>
      </div>

      <div v-if="overview.backups.length" class="worlds__part">
        <h2 class="worlds__title">Backups</h2>
        <div class="rows">
          <div v-for="backup in overview.backups" :key="backup.file_name" class="row">
            <span class="row__text">
              <span class="row__title">{{ backup.world }}</span>
              <span class="row__meta">{{ formatDateTime(backup.created_at) }}, {{ formatBytes(backup.size_bytes) }}</span>
            </span>
            <span class="row__aside">{{ backup.automatic ? 'Automatic' : 'Manual' }}</span>
            <span class="row__actions">
              <button class="btn btn--secondary btn--small" title="Adds the backup as a separate world" :disabled="busy !== null" @click="restore(backup)">
                {{ busy === backup.file_name ? 'Restoring' : 'Restore' }}
              </button>
              <button class="icon-btn icon-btn--small" aria-label="Delete backup" title="Delete backup" :disabled="busy !== null" @click="pendingDelete = backup">
                <AppIcon name="trash" :size="14" />
              </button>
            </span>
          </div>
        </div>
      </div>
    </template>

    <ConfirmDialog
      v-if="pendingDelete"
      title="Delete backup"
      :message="`Delete the backup of “${pendingDelete.world}” from ${formatDateTime(pendingDelete.created_at)}? This cannot be undone.`"
      confirm-label="Delete backup"
      danger
      :busy="busy !== null"
      @cancel="pendingDelete = null"
      @confirm="removeBackup"
    />
  </section>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import AppIcon from '@/components/AppIcon.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import { backupWorld, deleteWorldBackup, listWorlds, openInstanceFolder, restoreWorldBackup } from '@/api'
import { useNotificationsStore } from '@/stores/notifications'
import type { WorldBackup, WorldOverview } from '@/types'
import { formatBytes, formatDateTime, formatRelative } from '@/utils/format'

const props = defineProps<{ instanceId: string; locked: boolean }>()

const notifications = useNotificationsStore()
const overview = ref<WorldOverview>({ worlds: [], backups: [] })
const loading = ref(true)
const error = ref<string | null>(null)
const busy = ref<string | null>(null)
const pendingDelete = ref<WorldBackup | null>(null)

async function load() {
  const id = props.instanceId
  try {
    const result = await listWorlds(id)
    if (id !== props.instanceId) return
    overview.value = result
    error.value = null
  } catch (e) {
    if (id === props.instanceId) error.value = String(e)
  } finally {
    if (id === props.instanceId) loading.value = false
  }
}

async function perform(key: string, failure: string, action: () => Promise<void>) {
  busy.value = key
  try {
    await action()
    await load()
  } catch (e) {
    notifications.notifyError(failure, String(e))
  } finally {
    busy.value = null
  }
}

function backUp(folder: string, name: string) {
  return perform(folder, 'Could not back up the world', async () => {
    await backupWorld(props.instanceId, folder)
    notifications.notifySuccess('World backed up', name)
  })
}

function restore(backup: WorldBackup) {
  return perform(backup.file_name, 'Could not restore the backup', async () => {
    const folder = await restoreWorldBackup(props.instanceId, backup.file_name)
    notifications.notifySuccess('Backup restored', `It was added as the world folder “${folder}”.`)
  })
}

async function removeBackup() {
  const backup = pendingDelete.value
  if (!backup) return
  await perform(backup.file_name, 'Could not delete the backup', () => deleteWorldBackup(props.instanceId, backup.file_name))
  pendingDelete.value = null
}

async function openSaves() {
  try {
    await openInstanceFolder(props.instanceId, 'saves')
  } catch (e) {
    notifications.notifyError('Could not open folder', String(e))
  }
}

watch(
  () => [props.instanceId, props.locked],
  ([id], previous) => {
    if (id !== previous?.[0]) loading.value = true
    load()
  },
  { immediate: true }
)
</script>

<style scoped>
.worlds {
  display: flex;
  flex-direction: column;
  gap: 1.75rem;
}

.worlds__part {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.worlds__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.worlds__title {
  font-size: 1rem;
}
</style>
