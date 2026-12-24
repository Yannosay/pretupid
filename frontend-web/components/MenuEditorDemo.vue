<template>
  <div class="studio">
    <div class="studio__presets" role="radiogroup" aria-label="Preset">
      <button
        v-for="preset in menuPresets"
        :key="preset.id"
        type="button"
        role="radio"
        class="studio__preset"
        :class="{ 'studio__preset--active': menu.id === preset.id }"
        :aria-checked="menu.id === preset.id"
        @click="choose(preset)"
      >
        {{ preset.id }}
      </button>
    </div>

    <div ref="stage" class="studio__stage" @pointerdown.self="selected = null">
      <MenuPanorama v-if="(menu.background.backdrop ?? 'PANORAMA') === 'PANORAMA'" class="studio__layer" />
      <canvas ref="canvas" class="studio__layer" aria-hidden="true" />

      <template v-if="assets">
        <button
          v-for="(item, index) in menu.elements"
          :key="`${revision}-${index}`"
          type="button"
          class="studio__item"
          :class="{ 'studio__item--selected': selected === item }"
          :style="itemStyle(item)"
          :aria-label="label(item)"
          :aria-pressed="selected === item"
          @pointerenter="hovered = item"
          @pointerleave="hovered = null"
          @pointerdown="grab($event, item)"
          @pointermove="drag($event, item)"
          @pointerup="drop"
          @pointercancel="drop"
          @keydown="nudge($event, item)"
          @focus="selected = item"
        />
      </template>

      <span v-if="guides.x !== null" class="studio__guide studio__guide--x" :style="{ left: `${(guides.x / STAGE_WIDTH) * 100}%` }" />
      <span v-if="guides.y !== null" class="studio__guide studio__guide--y" :style="{ top: `${(guides.y / STAGE_HEIGHT) * 100}%` }" />
    </div>

    <div class="studio__tools">
      <button type="button" class="btn btn--secondary btn--small" :disabled="full" @click="add('BUTTON')">Add button</button>
      <button type="button" class="btn btn--secondary btn--small" :disabled="full" @click="add('TEXT')">Add text</button>
      <button type="button" class="btn btn--secondary btn--small" :disabled="full" @click="add('SPRITE')">Add item</button>
      <label class="studio__field">
        Effect
        <select class="input" :value="menu.background.effect ?? 'NONE'" @change="setEffect(($event.target as HTMLSelectElement).value)">
          <option v-for="option in effects" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
      </label>
      <template v-if="selected">
        <label v-if="hasText" class="studio__field">
          Text
          <input class="input" :value="selected.text ?? ''" maxlength="40" :placeholder="elementText(selected)" @input="selected.text = ($event.target as HTMLInputElement).value" />
        </label>
        <label v-if="selected.type === 'BUTTON'" class="studio__field">
          Style
          <select class="input" :value="selected.button_style ?? 'VANILLA'" @change="setStyle(($event.target as HTMLSelectElement).value)">
            <option v-for="style in STYLES" :key="style" :value="style">{{ style.charAt(0) + style.slice(1).toLowerCase() }}</option>
          </select>
        </label>
        <button v-if="selected.type === 'SPRITE'" type="button" class="btn btn--secondary btn--small" @click="nextSprite">Change item</button>
        <button type="button" class="btn btn--secondary btn--small" @click="remove">Delete</button>
      </template>
      <button type="button" class="btn btn--small studio__copy" @click="copy">{{ copied ? 'Copied' : 'Copy menu code' }}</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { loadMenuAssets, SPRITE_CHOICES, type MenuAssets } from '~/utils/menuAssets'
import { MENU_EFFECTS } from '~/utils/menuEffects'
import { MenuPainter } from '~/utils/menuPainter'
import {
  copyPreset,
  elementBox,
  elementText,
  MAX_ELEMENTS,
  menuCode,
  menuPresets,
  placeElement,
  snap,
  STAGE_HEIGHT,
  STAGE_WIDTH,
  type MenuElementType,
  type MenuItem,
  type MenuPreset
} from '~/utils/menuStudio'

const STYLES = ['VANILLA', 'SLAB', 'GLASS', 'OUTLINE', 'CLASSIC', 'PLAIN']
const EFFECT_COLORS: Record<string, string> = {
  FIREFLIES: '#FFFFF2D6',
  SNOW: '#FFFFFFFF',
  RAIN: '#FFB9D4F2',
  EMBERS: '#FFFF7A2E',
  HEARTS: '#FFFF6FA8',
  PETALS: '#FFFFB7D5',
  BUBBLES: '#FFBFE6FF',
  STARS: '#FFB9BDFF',
  FOG: '#FF9A94B8'
}

const menu = ref<MenuPreset>(copyPreset(menuPresets[0]!))
const revision = ref(0)
const selected = ref<MenuItem | null>(null)
const hovered = shallowRef<MenuItem | null>(null)
const assets = shallowRef<MenuAssets | null>(null)
const guides = reactive<{ x: number | null; y: number | null }>({ x: null, y: null })
const stage = ref<HTMLElement | null>(null)
const canvas = ref<HTMLCanvasElement | null>(null)
const copied = ref(false)
const full = computed(() => menu.value.elements.length >= MAX_ELEMENTS)
const hasText = computed(() => ['BUTTON', 'TEXT', 'SPLASH'].includes(selected.value?.type ?? '') || selected.value?.logo_style === 'TEXT')
const effects = MENU_EFFECTS
let held: { x: number; y: number } | null = null
let request = 0
let observer: IntersectionObserver | null = null
let onScreen = false
let reduced = false
let painter: MenuPainter | null = null
let resizer: ResizeObserver | null = null
let disposed = false
let copyTimer: ReturnType<typeof setTimeout> | null = null

function choose(preset: MenuPreset) {
  menu.value = copyPreset(preset)
  selected.value = null
  hovered.value = null
  revision.value++
}

function label(item: MenuItem): string {
  const names: Record<MenuElementType, string> = {
    LOGO: 'Logo',
    SPLASH: 'Splash text',
    BUTTON: elementText(item),
    ICONS: 'Icon buttons',
    ACCOUNT: 'Friends panel',
    NEWS: 'News panel',
    VERSION: 'Version text',
    TEXT: elementText(item),
    IMAGE: 'Image',
    SPRITE: 'Item',
    BOX: 'Box'
  }
  return names[item.type]
}

function itemStyle(item: MenuItem) {
  const box = elementBox(item, assets.value!)
  const tilt = item.tilt ?? (item.type === 'SPLASH' ? -20 : 0)
  return {
    left: `${(box.x / STAGE_WIDTH) * 100}%`,
    top: `${(box.y / STAGE_HEIGHT) * 100}%`,
    width: `${(box.width / STAGE_WIDTH) * 100}%`,
    height: `${(box.height / STAGE_HEIGHT) * 100}%`,
    transform: tilt ? `rotate(${tilt}deg)` : undefined
  }
}

function pointer(event: PointerEvent) {
  const box = stage.value!.getBoundingClientRect()
  return { x: ((event.clientX - box.left) / box.width) * STAGE_WIDTH, y: ((event.clientY - box.top) / box.height) * STAGE_HEIGHT }
}

function grab(event: PointerEvent, item: MenuItem) {
  if (event.button !== 0) return
  const at = pointer(event)
  const box = elementBox(item, assets.value!)
  held = { x: at.x - box.x, y: at.y - box.y }
  selected.value = item
  ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
}

function drag(event: PointerEvent, item: MenuItem) {
  if (!held || selected.value !== item) return
  const at = pointer(event)
  const box = elementBox(item, assets.value!)
  const others = menu.value.elements.filter((other) => other !== item).map((other) => elementBox(other, assets.value!))
  const x = snap(at.x - held.x, box.width, STAGE_WIDTH, others.flatMap((other) => [other.x, other.x + other.width / 2, other.x + other.width]))
  const y = snap(at.y - held.y, box.height, STAGE_HEIGHT, others.flatMap((other) => [other.y, other.y + other.height]))
  guides.x = x.guide
  guides.y = y.guide
  placeElement(item, x.value, y.value, assets.value!)
}

function drop() {
  held = null
  guides.x = null
  guides.y = null
}

function nudge(event: KeyboardEvent, item: MenuItem) {
  if (event.key === 'Delete' || event.key === 'Backspace') {
    event.preventDefault()
    remove()
    return
  }
  const moves: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }
  const move = moves[event.key]
  if (!move) return
  event.preventDefault()
  const step = event.shiftKey ? 5 : 1
  const box = elementBox(item, assets.value!)
  placeElement(item, box.x + move[0] * step, box.y + move[1] * step, assets.value!)
}

function add(type: 'BUTTON' | 'TEXT' | 'SPRITE') {
  const reference = menu.value.elements.find((item) => item.type === 'BUTTON')
  const position = { anchorX: 'CENTER' as const, anchorY: 'CENTER' as const, offsetX: 0, offsetY: type === 'TEXT' ? -52 : 112 }
  const item: MenuItem =
    type === 'BUTTON'
      ? { type, position, action: 'SCREENSHOTS', width: 120, height: 20, button_style: reference?.button_style, fill: reference?.fill, color: reference?.color }
      : type === 'TEXT'
        ? { type, position, text: 'Hello!', scale: 2 }
        : { type, position: { ...position, offsetX: -170, offsetY: 60 }, sprite: SPRITE_CHOICES[0], scale: 3, motion: 'FLOAT' }
  menu.value.elements.push(item)
  selected.value = menu.value.elements[menu.value.elements.length - 1]!
}

function remove() {
  const index = menu.value.elements.indexOf(selected.value as MenuItem)
  if (index >= 0) menu.value.elements.splice(index, 1)
  selected.value = null
  hovered.value = null
  revision.value++
}

function nextSprite() {
  if (!selected.value) return
  selected.value.sprite = SPRITE_CHOICES[(SPRITE_CHOICES.indexOf(selected.value.sprite ?? '') + 1) % SPRITE_CHOICES.length]
}

function setStyle(style: string) {
  if (selected.value) selected.value.button_style = style
}

function setEffect(effect: string) {
  menu.value.background.effect = effect
  menu.value.background.effect_color = EFFECT_COLORS[effect]
  menu.value.background.effect_amount = 60
}

async function copy() {
  try {
    await navigator.clipboard.writeText(menuCode(menu.value))
    copied.value = true
    if (copyTimer) clearTimeout(copyTimer)
    copyTimer = setTimeout(() => (copied.value = false), 2000)
  } catch {
    copied.value = false
  }
}

function resize() {
  if (!canvas.value || !stage.value) return
  const scale = Math.max(1, Math.ceil((stage.value.clientWidth * Math.min(2, window.devicePixelRatio || 1)) / STAGE_WIDTH))
  if (canvas.value.width !== STAGE_WIDTH * scale) {
    canvas.value.width = STAGE_WIDTH * scale
    canvas.value.height = STAGE_HEIGHT * scale
  }
  wake()
}

function wake() {
  if (!request && painter) request = requestAnimationFrame(frame)
}

function frame(now: number) {
  request = 0
  if (!painter || !canvas.value) return
  painter.paint(menu.value, canvas.value.width / STAGE_WIDTH, reduced ? 0 : now / 1000, hovered.value)
  if (onScreen && !reduced) wake()
}

watch([menu, hovered], wake, { deep: true })

onMounted(async () => {
  reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  if (!stage.value) return
  await nearViewport(stage.value)
  if (disposed) return
  const loaded = await loadMenuAssets()
  const context = canvas.value?.getContext('2d')
  if (disposed || !context || !stage.value) return
  painter = new MenuPainter(context, loaded)
  assets.value = loaded
  resizer = new ResizeObserver(resize)
  resizer.observe(stage.value)
  observer = new IntersectionObserver((entries) => {
    onScreen = entries.some((entry) => entry.isIntersecting)
    wake()
  })
  observer.observe(stage.value)
})

onBeforeUnmount(() => {
  disposed = true
  observer?.disconnect()
  resizer?.disconnect()
  if (request) cancelAnimationFrame(request)
  if (copyTimer) clearTimeout(copyTimer)
})
</script>

<style scoped lang="scss">
.studio {
  width: 100%;
  max-width: max(22rem, calc((100svh - 14.5rem) * 16 / 9));
  margin-inline: auto;
  display: flex;
  flex-direction: column;
  background-color: var(--bg-secondary);
  border-top: 3px solid var(--accent);
  border-radius: var(--edge-radius);
  box-shadow: 8px 8px 0 var(--shadow-color);
}

.studio__presets {
  display: flex;
  overflow-x: auto;
  scrollbar-width: thin;
}

.studio__preset {
  flex: 1 0 auto;
  padding: 0.85rem 1.1rem;
  font: inherit;
  font-weight: 600;
  text-transform: capitalize;
  color: var(--text-secondary);
  background: none;
  border: none;
  cursor: pointer;

  &:hover {
    color: var(--text-primary);
    background-color: var(--surface-hover);
  }
}

.studio__preset--active,
.studio__preset--active:hover {
  color: var(--accent-text);
  background-color: var(--accent);
}

.studio__stage {
  position: relative;
  aspect-ratio: 16 / 9;
  overflow: hidden;
  background-color: #15131e;
  user-select: none;
}

.studio__layer {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.studio__item {
  position: absolute;
  padding: 0;
  background: none;
  border: none;
  cursor: grab;
  touch-action: none;

  &:active {
    cursor: grabbing;
  }

  &:hover {
    outline: 1px solid rgba(255, 255, 255, 0.45);
    outline-offset: 2px;
  }
}

.studio__item--selected,
.studio__item--selected:hover,
.studio__item:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.studio__guide {
  position: absolute;
  background-color: var(--accent);
  pointer-events: none;
}

.studio__guide--x {
  top: 0;
  bottom: 0;
  width: 1px;
}

.studio__guide--y {
  left: 0;
  right: 0;
  height: 1px;
}

.studio__tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.6rem;
  padding: 1rem 1.1rem;

  .input {
    width: auto;
    min-width: 0;
    max-width: 11rem;
    padding-block: 0.4rem;
  }
}

.studio__field {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  font-weight: 600;
}

.studio__copy {
  margin-left: auto;
}
</style>
