<template>
  <canvas ref="canvasRef" class="skin-figure" :width="WIDTH" :height="HEIGHT" aria-hidden="true"></canvas>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { loadImage } from '@ui/blockTextures'
import type { SkinModelType } from '@/types/profile'

const props = defineProps<{ texture: string; model: SkinModelType }>()

const WIDTH = 16
const HEIGHT = 32
const canvasRef = ref<HTMLCanvasElement | null>(null)
let generation = 0

async function draw() {
  const current = ++generation
  const image = await loadImage(props.texture).catch(() => null)
  const context = canvasRef.value?.getContext('2d')
  if (!context || current !== generation) return
  context.clearRect(0, 0, WIDTH, HEIGHT)
  if (!image) return

  const unit = image.naturalWidth / 64
  const legacy = image.naturalHeight < image.naturalWidth
  const arm = props.model === 'slim' ? 3 : 4
  context.imageSmoothingEnabled = false

  const part = (u: number, v: number, width: number, height: number, x: number, y: number, mirrored = false) => {
    context.save()
    context.translate(mirrored ? x + width : x, y)
    if (mirrored) context.scale(-1, 1)
    context.drawImage(image, u * unit, v * unit, width * unit, height * unit, 0, 0, width, height)
    context.restore()
  }

  part(8, 8, 8, 8, 4, 0)
  part(20, 20, 8, 12, 4, 8)
  part(44, 20, arm, 12, 4 - arm, 8)
  part(4, 20, 4, 12, 4, 20)
  if (legacy) {
    part(44, 20, arm, 12, 12, 8, true)
    part(4, 20, 4, 12, 8, 20, true)
  } else {
    part(36, 52, arm, 12, 12, 8)
    part(20, 52, 4, 12, 8, 20)
    part(20, 36, 8, 12, 4, 8)
    part(44, 36, arm, 12, 4 - arm, 8)
    part(52, 52, arm, 12, 12, 8)
    part(4, 36, 4, 12, 4, 20)
    part(4, 52, 4, 12, 8, 20)
  }
  part(40, 8, 8, 8, 4, 0)
}

onMounted(draw)
watch(() => [props.texture, props.model], draw)
</script>

<style scoped>
.skin-figure {
  display: block;
  image-rendering: pixelated;
}
</style>
