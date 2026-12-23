<template>
  <section class="week">
    <header class="week__header">
      <h2 class="week__title">Last 7 days</h2>
      <span v-if="total > 0" class="week__total">{{ formatPlaytime(total) }}</span>
    </header>
    <div class="week__chart" role="img" :aria-label="summary">
      <div v-for="day in days" :key="day.key" class="week__day" :title="day.title">
        <div class="week__stack">
          <InstanceIcon v-for="(instance, index) in day.blocks" :key="index" :instance="instance" :size="BLOCK_SIZE" class="week__block" />
        </div>
        <span class="week__label" :class="{ 'week__label--today': day.today }">{{ day.label }}</span>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import { listPlaySessions } from '@/api'
import { useInstanceStore } from '@/stores/instances'
import type { Instance, PlaySession } from '@/types'
import { formatPlaytime } from '@/utils/format'

const DAYS = 7
const MAX_BLOCKS = 6
const BLOCK_SIZE = 26
const BLOCK_STEPS = [900, 1800, 3600, 7200, 14400]

const instanceStore = useInstanceStore()
const sessions = ref<PlaySession[]>([])

function dayKey(date: Date): string {
  return `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`
}

const totals = computed(() => {
  const byDay = new Map<string, Map<string, number>>()
  for (const session of sessions.value) {
    const key = dayKey(new Date(session.started_at))
    const day = byDay.get(key) ?? new Map<string, number>()
    day.set(session.instance_id, (day.get(session.instance_id) ?? 0) + session.seconds)
    byDay.set(key, day)
  }
  return byDay
})

const total = computed(() => sessions.value.reduce((sum, session) => sum + session.seconds, 0))

const secondsPerBlock = computed(() => {
  const longest = Math.max(0, ...[...totals.value.values()].map((day) => [...day.values()].reduce((sum, value) => sum + value, 0)))
  return BLOCK_STEPS.find((step) => longest / step <= MAX_BLOCKS) ?? Math.ceil(longest / MAX_BLOCKS)
})

const days = computed(() =>
  Array.from({ length: DAYS }, (_, index) => {
    const date = new Date()
    date.setDate(date.getDate() - (DAYS - 1 - index))
    const played = [...(totals.value.get(dayKey(date)) ?? [])]
      .map(([id, seconds]) => ({ instance: instanceStore.byId(id), seconds }))
      .filter((entry): entry is { instance: Instance; seconds: number } => !!entry.instance && entry.seconds > 0)
      .sort((a, b) => b.seconds - a.seconds)
    const blocks = played
      .flatMap(({ instance, seconds }) => Array<Instance>(Math.max(1, Math.round(seconds / secondsPerBlock.value))).fill(instance))
      .slice(0, MAX_BLOCKS)
    const label = date.toLocaleDateString(undefined, { weekday: 'short' })
    const detail = played.map(({ instance, seconds }) => `${instance.name}: ${formatPlaytime(seconds)}`).join('\n')
    return { key: dayKey(date), label, blocks, today: index === DAYS - 1, title: detail || 'Not played' }
  })
)

const summary = computed(() => (total.value > 0 ? `${formatPlaytime(total.value)} played in the last ${DAYS} days` : `Not played in the last ${DAYS} days`))

onMounted(async () => {
  try {
    sessions.value = await listPlaySessions(DAYS)
  } catch {
    sessions.value = []
  }
})
</script>

<style scoped lang="scss">
.week {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.week__header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 1rem;
}

.week__title {
  font-family: var(--font-pixel);
  font-size: calc(1.875rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.week__total {
  font-weight: 700;
}

.week__chart {
  display: grid;
  flex: 1;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 2px;
  min-height: 212px;
  padding: 1rem 0.75rem 0.7rem;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: var(--ledge);
}

.week__day {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.5rem;
  min-width: 0;
}

.week__stack {
  display: flex;
  flex: 1;
  flex-direction: column-reverse;
  align-items: center;
  width: 100%;
  border-bottom: 3px solid var(--border-strong);
}

.week__block {
  border-radius: 0;
}

.week__label {
  font-size: 0.8rem;
  color: var(--text-secondary);
}

.week__label--today {
  font-weight: 700;
  color: var(--text-primary);
}
</style>
