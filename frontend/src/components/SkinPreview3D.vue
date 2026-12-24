<template>
  <div
    ref="stageRef"
    class="skin-preview"
    :class="{ 'skin-preview--compact': compact, 'skin-preview--grabbing': dragging }"
    :style="compact ? { width: `${width}px`, height: `${height}px` } : undefined"
    @pointerdown="onPointerDown"
    @mousedown.prevent
    @dragstart.prevent
    @selectstart.prevent
    @contextmenu.prevent
  >
    <canvas ref="canvasRef" class="skin-preview__canvas" draggable="false"></canvas>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { SkinViewer, IdleAnimation, WalkingAnimation, FlyingAnimation } from 'skinview3d'
import { useSettingsStore } from '@/stores/settings'
import type { SkinModelType } from '@/types/profile'
import { createGrassPlatform, type GrassPlatform } from '@/utils/grassPlatform'

type AnimationType = 'idle' | 'walk' | 'fly'

const props = withDefaults(
  defineProps<{
    skinUrl: string
    capeUrl?: string | null
    width?: number
    height?: number
    compact?: boolean
    model?: SkinModelType | null
    animation?: AnimationType
    facing?: 'front' | 'back'
  }>(),
  { width: 300, height: 480, compact: false, capeUrl: null, model: null, animation: 'idle', facing: 'front' }
)

const DEFAULT_SKIN_URL = 'https://mc-heads.net/skin/MHF_Steve'
const COMPACT_CAMERA: [number, number, number] = [36, 16, 36]
const CAMERA_DIRECTION: [number, number, number] = [0.5, 0.3, 0.81]
const CAMERA_TARGET_Y = -8
const VIEW_HEIGHT = 58
const VIEW_WIDTH = 34
const FEET_Y = -16
const TURN_MS = 320

const canvasRef = ref<HTMLCanvasElement | null>(null)
const stageRef = ref<HTMLElement | null>(null)
const dragging = ref(false)
const settingsStore = useSettingsStore()

let viewer: SkinViewer | null = null
let platform: GrassPlatform | null = null
let resizeObserver: ResizeObserver | null = null
let turnFrame = 0
let loadGeneration = 0

function placeCamera() {
  if (!viewer) return
  if (props.compact) {
    viewer.controls.target.set(0, 0, 0)
    viewer.camera.position.set(...COMPACT_CAMERA)
  } else {
    const halfFov = (viewer.camera.fov * Math.PI) / 360
    const distance = Math.max(VIEW_HEIGHT, VIEW_WIDTH / viewer.camera.aspect) / 2 / Math.tan(halfFov)
    const [x, y, z] = CAMERA_DIRECTION
    viewer.controls.target.set(0, CAMERA_TARGET_Y, 0)
    viewer.camera.position.set(x * distance, CAMERA_TARGET_Y + y * distance, z * distance)
  }
  viewer.controls.update()
}

function playAnimation(type: AnimationType) {
  if (!viewer) return
  if (type === 'walk') viewer.animation = new WalkingAnimation()
  else if (type === 'fly') viewer.animation = new FlyingAnimation()
  else viewer.animation = new IdleAnimation()
}

function turn() {
  cancelAnimationFrame(turnFrame)
  if (!viewer) return
  const wrapper = viewer.playerWrapper
  const from = wrapper.rotation.y
  const to = props.facing === 'back' ? Math.PI : 0
  if (settingsStore.settings.motion === 'reduced') {
    wrapper.rotation.y = to
    return
  }
  const startedAt = performance.now()
  const step = (now: number) => {
    const progress = Math.min(1, Math.max(0, now - startedAt) / TURN_MS)
    wrapper.rotation.y = from + (to - from) * (1 - (1 - progress) ** 3)
    if (progress < 1) turnFrame = requestAnimationFrame(step)
  }
  turnFrame = requestAnimationFrame(step)
}

function fitStage() {
  const stage = stageRef.value
  if (!viewer || !stage || !stage.clientWidth || !stage.clientHeight) return
  viewer.setSize(stage.clientWidth, stage.clientHeight)
  placeCamera()
}

defineExpose({ resetCamera: placeCamera })

async function loadSkin(url: string) {
  if (!viewer) return
  const generation = ++loadGeneration
  try {
    await viewer.loadSkin(url || DEFAULT_SKIN_URL, { model: props.model === 'slim' ? 'slim' : props.model === 'classic' ? 'default' : 'auto-detect' })
  } catch {
    if (viewer && generation === loadGeneration && url !== DEFAULT_SKIN_URL) {
      await viewer.loadSkin(DEFAULT_SKIN_URL, { model: 'auto-detect' }).catch(() => undefined)
    }
  }
}

async function loadCape(url: string | null) {
  if (!viewer) return
  if (!url) {
    viewer.resetCape()
    return
  }
  await viewer.loadCape(url).catch(() => viewer?.resetCape())
}

function onPointerDown(event: PointerEvent) {
  if (event.button !== 0) return
  window.getSelection()?.removeAllRanges()
  dragging.value = true
  window.addEventListener('pointerup', onPointerEnd, { once: true })
  window.addEventListener('pointercancel', onPointerEnd, { once: true })
}

function onPointerEnd() {
  dragging.value = false
  window.removeEventListener('pointerup', onPointerEnd)
  window.removeEventListener('pointercancel', onPointerEnd)
}

onMounted(() => {
  if (!canvasRef.value) return
  viewer = new SkinViewer({
    canvas: canvasRef.value,
    width: props.width,
    height: props.height,
    zoom: 1.2
  })
  viewer.controls.enableZoom = !props.compact
  viewer.controls.enablePan = false
  viewer.controls.enableRotate = true
  if (!props.compact) {
    viewer.controls.minDistance = 35
    viewer.controls.maxDistance = 130
    viewer.controls.maxPolarAngle = Math.PI * 0.6
    platform = createGrassPlatform(FEET_Y)
    viewer.scene.add(platform.mesh)
    if (stageRef.value) {
      resizeObserver = new ResizeObserver(fitStage)
      resizeObserver.observe(stageRef.value)
    }
    fitStage()
  } else {
    placeCamera()
  }
  playAnimation(props.animation)
  void loadSkin(props.skinUrl)
  void loadCape(props.capeUrl)
})

watch(
  () => [props.skinUrl, props.model] as const,
  ([url]) => void loadSkin(url)
)

watch(
  () => props.capeUrl,
  (url) => void loadCape(url)
)

watch(() => props.animation, playAnimation)
watch(() => props.facing, turn)

onBeforeUnmount(() => {
  loadGeneration++
  onPointerEnd()
  cancelAnimationFrame(turnFrame)
  resizeObserver?.disconnect()
  platform?.dispose()
  viewer?.dispose()
  viewer = null
})
</script>

<style scoped lang="scss">
.skin-preview {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  cursor: grab;
  user-select: none;
  -webkit-user-select: none;
  -webkit-user-drag: none;
  touch-action: none;
}

.skin-preview--grabbing {
  cursor: grabbing;
}

.skin-preview__canvas {
  position: absolute;
  inset: 0;
  display: block;
  max-width: none;
  -webkit-user-drag: none;
}
</style>
