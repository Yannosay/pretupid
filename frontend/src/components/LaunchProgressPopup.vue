<template>
  <Transition name="launch-popup">
    <div v-if="visible && activeState && launchStore.activeInstanceId" class="launch-popup" :class="{ 'launch-popup--raised': raised }" role="status">
      <div class="launch-popup__header">
        <span class="launch-popup__title">{{ instanceName }}</span>
        <button class="icon-btn icon-btn--small" title="Cancel" aria-label="Cancel" @click="cancel">
          <AppIcon name="x" :size="14" />
        </button>
      </div>
      <div class="progress-bar" :class="{ 'progress-bar--indeterminate': indeterminate }">
        <div class="progress-bar__fill" :style="indeterminate ? undefined : { width: progressPercent + '%' }" />
      </div>
      <p class="launch-popup__message">
        <span>{{ overall?.stage ?? activeState.progress?.message }}</span>
        <span v-if="!indeterminate" class="launch-popup__percent">{{ progressPercent }}%</span>
      </p>
      <p v-if="overall?.detail" class="launch-popup__detail">{{ overall.detail }}</p>
    </div>
  </Transition>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from '@/components/AppIcon.vue'
import { useLaunchStore } from '@/stores/launch'
import { useInstanceStore } from '@/stores/instances'

defineProps<{ raised?: boolean }>()

const launchStore = useLaunchStore()
const instanceStore = useInstanceStore()

const activeState = computed(() => launchStore.activeState)
const visible = computed(() => !!activeState.value?.progress && !activeState.value.running)
const instanceName = computed(() => {
  if (!launchStore.activeInstanceId) return ''
  return instanceStore.byId(launchStore.activeInstanceId)?.name ?? 'Instance'
})
const overall = computed(() => activeState.value?.overall ?? null)
const progressPercent = computed(() => overall.value?.percent ?? 0)
const indeterminate = computed(() => !activeState.value?.progress || progressPercent.value === 0)

function cancel() {
  if (launchStore.activeInstanceId) launchStore.stop(launchStore.activeInstanceId).catch(() => void 0)
}
</script>

<style scoped lang="scss">
.launch-popup {
  position: fixed;
  right: 1.25rem;
  bottom: 1.25rem;
  z-index: 1500;
  width: 340px;
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
  padding: 0.9rem 1rem;
  background-color: var(--bg-secondary);
  border: 2px solid var(--border-strong);
  border-radius: var(--edge-radius);
  box-shadow: 6px 6px 0 var(--shadow-color);
}

.launch-popup--raised {
  bottom: 92px;
}

.launch-popup__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.launch-popup__title {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-weight: 700;
}

.launch-popup__message {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  margin: 0;
  font-size: 0.95rem;
  color: var(--text-secondary);
  word-break: break-word;
}

.launch-popup__detail {
  margin: -0.35rem 0 0;
  font-size: 0.78rem;
  color: var(--text-dim);
}

.launch-popup__percent {
  flex-shrink: 0;
  font-family: var(--font-ui);
  font-size: 0.85rem;
}

.launch-popup-enter-active,
.launch-popup-leave-active {
  transition: opacity 0.15s ease, transform 0.15s ease;
}

.launch-popup-enter-from,
.launch-popup-leave-to {
  opacity: 0;
  transform: translateY(8px);
}
</style>
