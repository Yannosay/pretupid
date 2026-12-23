<template>
  <div class="wearable-preview">
    <canvas ref="canvasRef" class="wearable-preview__canvas" />
    <p v-if="problem" class="wearable-preview__problem">{{ problem }}</p>
    <div class="wearable-preview__controls">
      <label><input v-model="walking" type="checkbox" /> Walking</label>
      <label><input v-model="crouching" type="checkbox" /> Sneaking</label>
      <button type="button" class="btn btn--ghost btn--small" @click="resetView">Reset view</button>
    </div>
  </div>
</template>

<script setup lang="ts">
const props = defineProps<{
  kind: WearableKind
  model: PreviewModel | null
  textureUrl: string | null
}>()

const canvasRef = ref<HTMLCanvasElement | null>(null)
const problem = ref('')
const walking = ref(false)
const crouching = ref(false)

let stage: WearableStage | null = null
let rebuildTimer: ReturnType<typeof setTimeout> | null = null

async function rebuild() {
  try {
    await stage?.wear(props.model ? [{ kind: props.kind, model: props.model, textureUrl: props.textureUrl }] : [])
    problem.value = ''
  } catch (error) {
    problem.value = error instanceof Error ? error.message : 'The model could not be previewed'
  }
}

function scheduleRebuild() {
  if (rebuildTimer) clearTimeout(rebuildTimer)
  rebuildTimer = setTimeout(() => void rebuild(), 150)
}

function resetView() {
  stage?.show(props.kind)
}

onMounted(() => {
  if (!canvasRef.value) return
  stage = new WearableStage(canvasRef.value, true)
  resetView()
  void rebuild()
})

watch(() => [props.model, props.textureUrl, props.kind], scheduleRebuild, { deep: true })
watch(() => props.kind, resetView)
watch([walking, crouching], () => {
  if (stage) {
    stage.walking = walking.value
    stage.crouching = crouching.value
  }
})

onBeforeUnmount(() => {
  if (rebuildTimer) clearTimeout(rebuildTimer)
  stage?.dispose()
  stage = null
})
</script>

<style scoped lang="scss">
.wearable-preview {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.wearable-preview__canvas {
  width: 100%;
  aspect-ratio: 4 / 5;
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  background: var(--well-bg);
  cursor: grab;
}

.wearable-preview__problem {
  margin: 0;
  color: var(--danger);
  font-size: 0.85rem;
}

.wearable-preview__controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.75rem;
  font-size: 0.85rem;
  color: var(--text-secondary);

  label {
    display: inline-flex;
    align-items: center;
    gap: 0.3rem;
  }
}
</style>
