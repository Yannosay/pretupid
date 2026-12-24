<template>
  <div class="storage">
    <p v-if="error" class="form-error">{{ error }}</p>
    <p v-else-if="!entries" class="form-hint">Calculating</p>
    <template v-else>
      <span class="storage__total">{{ total ? formatBytes(total) : 'Empty' }}</span>
      <ul v-if="total" class="storage__list">
        <li v-for="entry in entries" :key="entry.label" class="storage__row">
          <span>{{ entry.label }}</span>
          <span class="storage__track"><span class="storage__bar" :style="{ width: `${(entry.size_bytes / total) * 100}%` }" /></span>
          <span class="storage__size">{{ formatBytes(entry.size_bytes) }}</span>
        </li>
      </ul>
      <button v-if="hasLogs" class="btn btn--secondary btn--small storage__clear" :disabled="clearing" @click="clear">
        {{ clearing ? 'Deleting' : 'Delete logs and crash reports' }}
      </button>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { clearInstanceLogs, getInstanceStorage } from '@/api'
import { useNotificationsStore } from '@/stores/notifications'
import { formatBytes } from '@/utils/format'
import type { StorageEntry } from '@/types'

const props = defineProps<{ instanceId: string }>()

const notifications = useNotificationsStore()
const entries = ref<StorageEntry[] | null>(null)
const error = ref('')
const clearing = ref(false)
const total = computed(() => entries.value?.reduce((sum, entry) => sum + entry.size_bytes, 0) ?? 0)
const hasLogs = computed(() => entries.value?.some((entry) => entry.label === 'Logs') ?? false)

async function clear() {
  clearing.value = true
  try {
    entries.value = await clearInstanceLogs(props.instanceId)
  } catch (e) {
    notifications.notifyError('Could not delete the logs', String(e))
  } finally {
    clearing.value = false
  }
}

onMounted(async () => {
  try {
    entries.value = await getInstanceStorage(props.instanceId)
  } catch (e) {
    error.value = String(e)
  }
})
</script>

<style scoped lang="scss">
.storage {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0.75rem;
}

.storage__total {
  font-size: 1.4rem;
  font-weight: 700;
}

.storage__list {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  width: 100%;
  margin: 0;
  padding: 0;
  list-style: none;
}

.storage__row {
  display: grid;
  grid-template-columns: 8rem 1fr 5rem;
  align-items: center;
  gap: 0.75rem;
}

.storage__track {
  height: 8px;
  background-color: var(--well-bg);
}

.storage__bar {
  display: block;
  min-width: 2px;
  height: 100%;
  background-color: var(--accent);
}

.storage__size {
  text-align: right;
  font-variant-numeric: tabular-nums;
  color: var(--text-secondary);
}
</style>
