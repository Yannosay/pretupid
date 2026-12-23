<template>
  <DemoWindow title="Crash finder" icon="bug">
    <p class="finder__status" role="status">{{ status }}</p>
    <div class="finder__grid" role="group" aria-label="Mods">
      <button
        v-for="(mod, index) in MODS"
        :key="mod"
        type="button"
        class="finder__mod"
        :class="{ 'finder__mod--off': isOff(index), 'finder__mod--found': found && index === culprit }"
        :disabled="running"
        @click="search(index)"
      >
        {{ mod }}
      </button>
    </div>
  </DemoWindow>
</template>

<script setup lang="ts">
const MODS = [
  'Sodium', 'Iris', 'Lithium', 'Mod Menu',
  'Create', 'JEI', 'Jade', 'Xaero Map',
  'Voice Chat', 'Zoomify', 'Waystones', 'Farmers',
  'Biomes', 'Backpacks', 'Quark', 'Clumps'
]
const STEP = 1100

const culprit = ref<number | null>(null)
const suspects = ref<number[]>([])
const enabled = ref<number[]>([])
const starts = ref(0)
const running = ref(false)
const status = ref('Pick a mod and let it crash the game')
const found = computed(() => culprit.value !== null && !running.value)
let timer: ReturnType<typeof setTimeout> | null = null

function isOff(index: number): boolean {
  if (culprit.value === null) return false
  return running.value ? !enabled.value.includes(index) : index !== culprit.value
}

function search(index: number) {
  culprit.value = index
  suspects.value = MODS.map((_, position) => position)
  starts.value = 0
  running.value = true
  step()
}

function step() {
  if (suspects.value.length === 1) {
    running.value = false
    status.value = `Found it: ${MODS[culprit.value!]}, after ${starts.value} starts instead of ${MODS.length}`
    return
  }
  const half = suspects.value.slice(0, suspects.value.length / 2)
  const crashes = half.includes(culprit.value!)
  enabled.value = half
  starts.value += 1
  status.value = `Start ${starts.value}: ${half.length} of ${suspects.value.length} suspects on, ${crashes ? 'still crashes' : 'runs fine'}`
  suspects.value = crashes ? half : suspects.value.slice(suspects.value.length / 2)
  timer = setTimeout(step, STEP)
}

onBeforeUnmount(() => {
  if (timer) clearTimeout(timer)
})
</script>

<style scoped lang="scss">
.finder__status {
  min-height: 3em;
  margin: 0;
  font-weight: 600;
}

.finder__grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 4px;
}

.finder__mod {
  min-width: 0;
  min-height: 56px;
  padding: 0.25rem;
  font: inherit;
  font-size: 0.95rem;
  font-weight: 600;
  color: var(--text-primary);
  background-color: var(--well-bg);
  border: 2px solid transparent;
  border-radius: var(--edge-radius);
  cursor: pointer;
  transition: opacity 0.25s linear;

  &:hover:enabled {
    border-color: var(--accent);
  }

  &:disabled {
    cursor: default;
  }
}

.finder__mod--off {
  opacity: 0.35;
}

.finder__mod--found {
  color: var(--accent-text);
  background-color: var(--accent);
}

@media (max-width: 480px) {
  .finder__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .finder__mod {
    min-height: 44px;
  }
}
</style>
