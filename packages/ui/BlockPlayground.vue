<template>
  <div class="blocks">
    <div ref="frame" class="blocks__world">
      <PixelScenery class="blocks__sky" seed="lost" :moving="!reduced" :fade="false" />
      <canvas
        ref="canvas"
        class="blocks__canvas"
        tabindex="0"
        role="application"
        :aria-label="`${label} built from blocks. Move with the arrow keys, mine or place with Enter.`"
        @pointerdown="onDown"
        @pointermove="onMove"
        @pointerup="release"
        @pointercancel="release"
        @pointerleave="onLeave"
        @keydown="onKey"
        @blur="keyboard = false"
      />
    </div>
    <div class="blocks__bar" role="group" aria-label="Blocks to place">
      <button
        v-for="id in HOTBAR"
        :key="id"
        type="button"
        class="blocks__slot"
        :class="{ 'blocks__slot--active': selected === id, 'blocks__slot--empty': !counts[id] }"
        :aria-pressed="selected === id"
        :aria-label="`${BLOCK_NAMES[id]}, ${counts[id]}`"
        :title="BLOCK_NAMES[id]"
        @click="selected = id"
      >
        <img :src="BLOCK_IMAGES[id]" alt="" width="32" height="32" />
        <span v-if="counts[id]" class="blocks__count">{{ counts[id] }}</span>
      </button>
      <button type="button" class="blocks__reset" @click="rebuild">Rebuild</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import PixelScenery from './PixelScenery.vue'
import { BLOCK_IMAGES, BREAK_STAGES, loadBlockTextures, TEXTURE_SIZE, type BlockTextures } from './blockTextures'
import { BLOCK_NAMES, BlockWorld, HOTBAR, type BlockId } from './blockWorld'

const props = defineProps<{ label: string }>()
const emit = defineEmits<{ (e: 'cleared'): void }>()

const WIDE_COLUMNS = 40
const NARROW_COLUMNS = 21
const NARROW_WIDTH = 620
const WIDE_ROWS = 15
const NARROW_ROWS = 16

const frame = ref<HTMLElement | null>(null)
const canvas = ref<HTMLCanvasElement | null>(null)
const selected = ref<BlockId>('tnt')
const counts = reactive<Record<BlockId, number>>({ grass: 0, dirt: 0, stone: 0, sand: 0, amethyst: 0, gold: 0, emerald: 0, tnt: 0 })
const keyboard = ref(false)
const reduced = ref(false)
let textures: BlockTextures | null = null
let disposed = false
let world: BlockWorld | null = null
let cursor: { x: number; y: number } | null = null
let holding = false
let request = 0
let last = 0
let cell = 16
let announced = false
let observer: ResizeObserver | null = null

function layout() {
  const width = frame.value?.clientWidth ?? 0
  if (!width || !canvas.value || !textures) return
  const narrow = width < NARROW_WIDTH
  const columns = narrow ? NARROW_COLUMNS : WIDE_COLUMNS
  if (!world || world.columns !== columns) {
    world = new BlockWorld(columns, narrow ? NARROW_ROWS : WIDE_ROWS, props.label, textures.palettes, !reduced.value)
    announced = false
    cursor = null
  }
  cell = TEXTURE_SIZE * Math.max(1, Math.ceil((width * Math.min(2, window.devicePixelRatio || 1)) / columns / TEXTURE_SIZE))
  canvas.value.width = cell * columns
  canvas.value.height = cell * world.rows
  sync()
  draw()
}

function rebuild() {
  world = null
  layout()
}

function sync() {
  if (!world) return
  Object.assign(counts, world.inventory)
  if (world.cleared && !announced) {
    announced = true
    emit('cleared')
  }
}

function wake() {
  if (!request) {
    last = performance.now()
    request = requestAnimationFrame(tick)
  }
}

function tick(now: number) {
  request = 0
  if (!world) return
  world.step(Math.min(0.05, (now - last) / 1000))
  last = now
  if (holding && cursor && !world.mining) world.mine(cursor.x, cursor.y)
  sync()
  draw()
  if (world.active) request = requestAnimationFrame(tick)
}

function draw() {
  const context = canvas.value?.getContext('2d')
  if (!context || !canvas.value || !world || !textures) return
  context.imageSmoothingEnabled = false
  context.setTransform(1, 0, 0, 1, 0, 0)
  context.clearRect(0, 0, canvas.value.width, canvas.value.height)
  if (world.shake > 0) context.translate(Math.round(Math.sin(last / 14) * world.shake * cell * 0.2), Math.round(Math.cos(last / 11) * world.shake * cell * 0.2))
  for (let x = 0; x < world.columns; x++) {
    for (let y = 0; y < world.rows; y++) {
      const id = world.get(x, y)
      if (!id) {
        if (y >= world.surface[x]) paintCave(context, x, y)
        continue
      }
      context.drawImage(textures.blocks[id], x * cell, y * cell, cell, cell)
      const fuse = world.fuse(x, y)
      if (fuse && Math.floor(fuse.left * 8) % 2 === 0) {
        context.fillStyle = 'rgba(255, 255, 255, 0.6)'
        context.fillRect(x * cell, y * cell, cell, cell)
      }
    }
  }
  for (const block of world.falling) context.drawImage(textures.blocks[block.id], block.x * cell, block.y * cell, cell, cell)
  if (world.mining) paintCracks(context, world.mining)
  const pixel = Math.max(2, cell / 7)
  for (const particle of world.particles) {
    context.fillStyle = particle.color
    context.fillRect(particle.x * cell, particle.y * cell, pixel, pixel)
  }
  if (cursor) {
    context.strokeStyle = keyboard.value ? '#ffffff' : 'rgba(255, 255, 255, 0.75)'
    context.lineWidth = Math.max(1, cell / 12)
    context.strokeRect(cursor.x * cell, cursor.y * cell, cell, cell)
  }
}

function paintCave(context: CanvasRenderingContext2D, x: number, y: number) {
  if (!world || !textures) return
  context.drawImage(textures.blocks[y - world.surface[x] < 2 ? 'dirt' : 'stone'], x * cell, y * cell, cell, cell)
  context.fillStyle = 'rgba(12, 9, 22, 0.72)'
  context.fillRect(x * cell, y * cell, cell, cell)
}

function paintCracks(context: CanvasRenderingContext2D, target: { x: number; y: number; progress: number }) {
  if (!textures) return
  const stage = Math.min(BREAK_STAGES - 1, Math.floor(target.progress * BREAK_STAGES))
  context.drawImage(textures.cracks, stage * TEXTURE_SIZE, 0, TEXTURE_SIZE, TEXTURE_SIZE, target.x * cell, target.y * cell, cell, cell)
}

function locate(event: PointerEvent) {
  if (!canvas.value || !world) return null
  const box = canvas.value.getBoundingClientRect()
  const x = Math.floor(((event.clientX - box.left) / box.width) * world.columns)
  const y = Math.floor(((event.clientY - box.top) / box.height) * world.rows)
  return world.inside(x, y) ? { x, y } : null
}

function onDown(event: PointerEvent) {
  if (event.button !== 0 || !world) return
  keyboard.value = false
  cursor = locate(event)
  if (!cursor) return
  if (world.get(cursor.x, cursor.y)) {
    holding = true
    world.mine(cursor.x, cursor.y)
  } else {
    world.place(cursor.x, cursor.y, selected.value)
  }
  wake()
}

function onMove(event: PointerEvent) {
  const next = locate(event)
  if (!world || (next?.x === cursor?.x && next?.y === cursor?.y)) return
  keyboard.value = false
  cursor = next
  if (holding && cursor) world.mine(cursor.x, cursor.y)
  else world.mining = null
  wake()
}

function release() {
  holding = false
  if (world) world.mining = null
  wake()
}

function onLeave() {
  cursor = null
  release()
}

function onKey(event: KeyboardEvent) {
  if (!world) return
  const moves: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }
  const move = moves[event.key]
  if (move) {
    const from = cursor ?? { x: Math.floor(world.columns / 2), y: Math.floor(world.rows / 2) }
    cursor = { x: Math.min(world.columns - 1, Math.max(0, from.x + move[0])), y: Math.min(world.rows - 1, Math.max(0, from.y + move[1])) }
  } else if ((event.key === 'Enter' || event.key === ' ') && cursor) {
    if (world.get(cursor.x, cursor.y)) {
      world.mine(cursor.x, cursor.y)
      world.finishMining()
    } else {
      world.place(cursor.x, cursor.y, selected.value)
    }
  } else {
    return
  }
  event.preventDefault()
  keyboard.value = true
  wake()
}

onMounted(async () => {
  reduced.value = window.matchMedia('(prefers-reduced-motion: reduce)').matches || document.documentElement.dataset.motion === 'reduced'
  textures = await loadBlockTextures()
  if (disposed) return
  layout()
  observer = new ResizeObserver(layout)
  if (frame.value) observer.observe(frame.value)
})

onBeforeUnmount(() => {
  disposed = true
  observer?.disconnect()
  if (request) cancelAnimationFrame(request)
})
</script>

<style scoped lang="scss">
.blocks {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  width: 100%;
}

.blocks__world {
  position: relative;
  overflow: hidden;
  aspect-ratio: 40 / 15;
  border-radius: var(--edge-radius);
}

.blocks__sky {
  position: absolute;
  inset: 0;
}

.blocks__canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  cursor: crosshair;
  touch-action: manipulation;
  user-select: none;
  -webkit-touch-callout: none;

  &:focus-visible {
    outline: 3px solid var(--accent);
    outline-offset: -3px;
  }
}

.blocks__bar {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.blocks__slot {
  position: relative;
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  padding: 0;
  background-color: var(--well-bg);
  border: 2px solid transparent;
  border-radius: var(--edge-radius);
  box-shadow: var(--well);
  cursor: pointer;

  img {
    image-rendering: pixelated;
  }
}

.blocks__slot--active {
  border-color: var(--accent);
}

.blocks__slot--empty img {
  opacity: 0.35;
}

.blocks__count {
  position: absolute;
  right: 3px;
  bottom: 1px;
  font-family: var(--font-ui);
  font-size: 0.8rem;
  font-weight: 700;
  line-height: 1;
  color: #ffffff;
  text-shadow: 1px 1px 0 #000000, -1px 1px 0 #000000, 1px -1px 0 #000000, -1px -1px 0 #000000;
}

.blocks__reset {
  margin-left: auto;
  padding: 0 1rem;
  height: 48px;
  font: inherit;
  font-weight: 600;
  color: var(--text-primary);
  background-color: var(--bg-tertiary);
  border: none;
  border-radius: var(--edge-radius);
  box-shadow: var(--slab);
  cursor: pointer;

  &:hover {
    background-color: var(--surface-hover);
  }
}

@media (max-width: 660px) {
  .blocks__world {
    aspect-ratio: 21 / 16;
  }
}
</style>
