<template>
  <div class="studio" @keydown="shortcut" @copy="onCopy($event, false)" @cut="onCopy($event, true)" @paste="onPaste">
    <canvas ref="glow" class="studio__glow" :width="GLOW_COLUMNS" :height="GLOW_ROWS" aria-hidden="true" />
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

    <div ref="stage" class="studio__stage" tabindex="-1" @pointerdown.self="selected = null">
      <MenuPanorama v-if="(menu.background.backdrop ?? 'PANORAMA') === 'PANORAMA'" class="studio__layer" />
      <canvas ref="canvas" class="studio__layer" aria-hidden="true" />

      <template v-if="assets">
        <button
          v-for="(item, index) in menu.elements"
          :key="`${revision}-${index}`"
          type="button"
          class="studio__item"
          :class="{ 'studio__item--selected': selected === item, 'studio__item--button': item.type === 'BUTTON' }"
          :style="frameStyle(item)"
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
        <div v-if="selected" class="studio__frame" :style="frameStyle(selected)" aria-hidden="true">
          <div class="studio__grips">
            <span
              v-if="turns(selected)"
              class="studio__turn"
              :class="{ 'studio__turn--below': turnBelow }"
              title="Rotate"
              @pointerdown="grabTurn"
              @pointermove="dragTurn"
              @pointerup="drop"
              @pointercancel="drop"
            />
            <span
              v-for="grip in gripsFor(selected)"
              :key="`${grip.horizontal} ${grip.vertical}`"
              class="studio__grip"
              :class="{ 'studio__grip--wide': !grip.horizontal, 'studio__grip--tall': !grip.vertical }"
              :style="gripStyle(grip)"
              @pointerdown="grabGrip($event, grip)"
              @pointermove="dragGrip"
              @pointerup="drop"
              @pointercancel="drop"
            />
          </div>
        </div>
      </template>

      <span v-if="guides.x !== null" class="studio__guide studio__guide--x" :style="{ left: `${(guides.x / STAGE_WIDTH) * 100}%` }" />
      <span v-if="guides.y !== null" class="studio__guide studio__guide--y" :style="{ top: `${(guides.y / STAGE_HEIGHT) * 100}%` }" />
    </div>

    <div class="studio__tools">
      <select class="input" aria-label="Add" :disabled="full || !assets" @change="addChosen($event.target as HTMLSelectElement)">
        <option value="" selected>Add...</option>
        <optgroup label="Elements">
          <option value="BUTTON">Button</option>
          <option value="TEXT">Text</option>
          <option value="SPRITE">Game texture</option>
          <option value="BOX">Box</option>
        </optgroup>
        <optgroup label="Logos">
          <option v-for="(logo, id) in LOGO_STYLES" :key="id" :value="`LOGO ${id}`">{{ logo.label }}</option>
        </optgroup>
        <optgroup label="Menu parts">
          <option value="SPLASH">Splash text</option>
          <option value="VERSION">Version text</option>
          <option v-for="type in missing" :key="type" :value="type">{{ TYPE_LABELS[type] }}</option>
        </optgroup>
      </select>
      <label class="studio__field">
        Effect
        <select class="input" :value="menu.background.effect ?? 'NONE'" @change="setEffect(($event.target as HTMLSelectElement).value)">
          <option v-for="option in effects" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
      </label>
      <button type="button" class="btn btn--secondary btn--small" :disabled="!undone.length" @click="restore(undone, redone)">Undo</button>
      <button type="button" class="btn btn--secondary btn--small" :disabled="!redone.length" @click="restore(redone, undone)">Redo</button>
      <button type="button" class="btn btn--secondary btn--small" :disabled="!assets" @click="pasteClicked">Paste</button>
      <span class="studio__note" role="status">{{ note }}</span>
      <button type="button" class="btn btn--small studio__copy" @click="copy">{{ copied ? 'Copied' : 'Copy menu code' }}</button>
    </div>

    <div class="studio__tools studio__tools--element">
      <template v-if="selected">
        <label v-if="selected.type === 'BUTTON'" class="studio__field">
          Action
          <select v-model="selected.action" class="input" @change="commit">
            <option v-for="(name, id) in ACTION_LABELS" :key="id" :value="id">{{ name }}</option>
          </select>
        </label>
        <label v-if="selected.type === 'LOGO' && selected.logo_style !== 'IMAGE'" class="studio__field">
          Logo
          <select class="input" :value="selected.logo_style ?? 'MINECRAFT'" @change="set('logo_style', ($event.target as HTMLSelectElement).value)">
            <option v-for="(logo, id) in LOGO_STYLES" :key="id" :value="id">{{ logo.label }}</option>
          </select>
        </label>
        <label v-if="hasText" class="studio__field">
          Text
          <input
            class="input"
            :value="selected.text ?? ''"
            maxlength="80"
            :placeholder="elementText(selected)"
            @input="selected.text = ($event.target as HTMLInputElement).value"
            @change="commit"
          />
        </label>
        <label v-if="selected.type === 'BUTTON'" class="studio__field">
          Style
          <select class="input" :value="selected.button_style ?? 'VANILLA'" @change="set('button_style', ($event.target as HTMLSelectElement).value)">
            <option v-for="style in STYLES" :key="style" :value="style">{{ style.charAt(0) + style.slice(1).toLowerCase() }}</option>
          </select>
        </label>
        <label v-if="selected.type === 'SPRITE' || selected.type === 'BUTTON'" class="studio__field">
          Texture
          <select class="input" :value="selected.sprite ?? ''" @change="set('sprite', ($event.target as HTMLSelectElement).value)">
            <option v-if="selected.type === 'BUTTON'" value="">None</option>
            <option v-if="selected.sprite && !SPRITE_CHOICES.includes(selected.sprite)" :value="selected.sprite">{{ spriteName(selected.sprite) }}</option>
            <option v-for="sprite in SPRITE_CHOICES" :key="sprite" :value="sprite">{{ spriteName(sprite) }}</option>
          </select>
        </label>
        <label v-if="hasFill" class="studio__field">
          Fill
          <input type="color" class="studio__color" :value="tint(selected.fill, selected.type === 'BOX' ? '#000000' : '#38344D')" @input="setTint('fill', $event)" @change="commit" />
        </label>
        <label v-if="hasColor" class="studio__field">
          Color
          <input type="color" class="studio__color" :value="tint(selected.color, selected.type === 'SPLASH' ? '#FFFF00' : '#FFFFFF')" @input="setTint('color', $event)" @change="commit" />
        </label>
        <label v-if="turns(selected)" class="studio__field">
          Rotation
          <input type="number" class="input studio__number" min="-180" max="180" :value="elementTurn(selected)" @change="setTurn($event.target as HTMLInputElement)" />
        </label>
        <button type="button" class="btn btn--secondary btn--small" @click="copyClicked">Copy</button>
        <button v-if="!UNIQUE.includes(selected.type)" type="button" class="btn btn--secondary btn--small" :disabled="full" @click="duplicate">Duplicate</button>
        <button type="button" class="btn btn--secondary btn--small" @click="reorder(1)">Front</button>
        <button type="button" class="btn btn--secondary btn--small" @click="reorder(-1)">Back</button>
        <button type="button" class="btn btn--secondary btn--small" @click="remove">Delete</button>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { loadMenuAssets, SPRITE_CHOICES, type MenuAssets } from '~/utils/menuAssets'
import { MENU_EFFECTS } from '~/utils/menuEffects'
import { MenuPainter } from '~/utils/menuPainter'
import {
  ACTION_LABELS,
  copyPreset,
  elementBox,
  elementCode,
  elementText,
  elementTurn,
  envelope,
  gripPoint,
  gripsFor,
  LOGO_STYLES,
  MAX_ELEMENTS,
  menuCode,
  menuPresets,
  parseElement,
  parseMenu,
  placeElement,
  resizeElement,
  snap,
  snapTurn,
  STAGE_HEIGHT,
  STAGE_WIDTH,
  turns,
  TYPE_LABELS,
  UNIQUE,
  type Grip,
  type MenuBox,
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
const hasFill = computed(() => selected.value?.type === 'BOX' || (selected.value?.type === 'BUTTON' && !['VANILLA', 'PLAIN'].includes(selected.value.button_style ?? 'VANILLA')))
const hasColor = computed(() => ['BUTTON', 'TEXT', 'SPLASH', 'VERSION', 'BOX', 'LOGO'].includes(selected.value?.type ?? '') && !['PRETUPID', 'IMAGE'].includes(selected.value?.logo_style ?? ''))
const missing = computed(() => UNIQUE.filter((type) => !menu.value.elements.some((item) => item.type === type)))
const undone = ref<string[]>([])
const redone = ref<string[]>([])
const note = ref('')
const stageWidth = ref(0)
const effects = MENU_EFFECTS
const HISTORY = 100
const GLOW_COLUMNS = 40
const GLOW_ROWS = 24
const GLOW_INTERVAL = 80
const GLOW_CROP = 0.12
const GLOW_SAMPLES: [number, number] = [6, 4]
const glow = ref<HTMLCanvasElement | null>(null)
let glowTime = 0
let samples: CanvasRenderingContext2D | null = null
const TURN_REACH = 40
let recorded = JSON.stringify(menu.value)
let clipboard = ''
let noteTimer: ReturnType<typeof setTimeout> | null = null
let held: { x: number; y: number } | null = null
let shaping: { box: MenuBox; grip: Grip; x: number; y: number } | null = null
let turning: { box: MenuBox; offset: number } | null = null
let request = 0
let observer: IntersectionObserver | null = null
let onScreen = false
let reduced = false
let painter: MenuPainter | null = null
let resizer: ResizeObserver | null = null
let disposed = false
let copyTimer: ReturnType<typeof setTimeout> | null = null

function commit() {
  const current = JSON.stringify(menu.value)
  if (current === recorded) return
  undone.value = [...undone.value.slice(1 - HISTORY), recorded]
  redone.value = []
  recorded = current
}

function show(next: MenuPreset, index = -1) {
  menu.value = next
  selected.value = menu.value.elements[index] ?? null
  hovered.value = null
  revision.value++
}

function restore(from: string[], to: string[]) {
  const previous = from.pop()
  if (previous === undefined) return
  to.push(recorded)
  recorded = previous
  show(JSON.parse(previous) as MenuPreset, menu.value.elements.indexOf(selected.value as MenuItem))
}

function choose(preset: MenuPreset) {
  show(copyPreset(preset))
  commit()
}

function label(item: MenuItem): string {
  return item.type === 'BUTTON' || item.type === 'TEXT' ? elementText(item) : TYPE_LABELS[item.type]
}

function spriteName(sprite: string): string {
  const name = sprite.replace('/heart/full', '/heart').split('/').pop()!.replace(/_/g, ' ')
  return name.charAt(0).toUpperCase() + name.slice(1)
}

function frameStyle(item: MenuItem) {
  const box = elementBox(item, assets.value!)
  const turn = elementTurn(item)
  return {
    left: `${(box.x / STAGE_WIDTH) * 100}%`,
    top: `${(box.y / STAGE_HEIGHT) * 100}%`,
    width: `${(box.width / STAGE_WIDTH) * 100}%`,
    height: `${(box.height / STAGE_HEIGHT) * 100}%`,
    transform: turn ? `rotate(${turn}deg)` : undefined
  }
}

const CURSORS = ['ew-resize', 'nwse-resize', 'ns-resize', 'nesw-resize']

function gripStyle(grip: Grip) {
  const angle = (Math.atan2(grip.vertical, grip.horizontal) * 180) / Math.PI + elementTurn(selected.value!)
  return {
    left: `${(grip.horizontal + 1) * 50}%`,
    top: `${(grip.vertical + 1) * 50}%`,
    cursor: CURSORS[((Math.round(angle / 45) % 4) + 4) % 4]
  }
}

const turnBelow = computed(() => {
  if (!selected.value || !assets.value || !stageWidth.value) return false
  const reach = TURN_REACH * (STAGE_WIDTH / stageWidth.value)
  const box = elementBox(selected.value, assets.value)
  const { x, y } = gripPoint({ ...box, y: box.y - reach, height: box.height + 2 * reach }, elementTurn(selected.value), { horizontal: 0, vertical: -1 })
  return x < 0 || y < 0 || x > STAGE_WIDTH || y > STAGE_HEIGHT
})

function pointer(event: PointerEvent) {
  const box = stage.value!.getBoundingClientRect()
  return { x: ((event.clientX - box.left) / box.width) * STAGE_WIDTH, y: ((event.clientY - box.top) / box.height) * STAGE_HEIGHT }
}

function grab(event: PointerEvent, item: MenuItem) {
  if (event.button !== 0) return
  const at = pointer(event)
  const box = envelope(item, assets.value!)
  held = { x: at.x - box.x, y: at.y - box.y }
  selected.value = item
  ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
}

function drag(event: PointerEvent, item: MenuItem) {
  if (!held || selected.value !== item) return
  const at = pointer(event)
  const box = envelope(item, assets.value!)
  const inner = elementBox(item, assets.value!)
  const others = menu.value.elements.filter((other) => other !== item).map((other) => envelope(other, assets.value!))
  const x = snap(at.x - held.x, box.width, STAGE_WIDTH, others.flatMap((other) => [other.x, other.x + other.width / 2, other.x + other.width]))
  const y = snap(at.y - held.y, box.height, STAGE_HEIGHT, others.flatMap((other) => [other.y, other.y + other.height]))
  guides.x = x.guide
  guides.y = y.guide
  placeElement(item, x.value + inner.x - box.x, y.value + inner.y - box.y, assets.value!)
}

function take(event: PointerEvent) {
  event.preventDefault()
  event.stopPropagation()
  ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
  focusSelected()
}

function grabGrip(event: PointerEvent, grip: Grip) {
  if (event.button !== 0 || !selected.value) return
  take(event)
  const at = pointer(event)
  const box = elementBox(selected.value, assets.value!)
  const point = gripPoint(box, elementTurn(selected.value), grip)
  shaping = { box, grip, x: point.x - at.x, y: point.y - at.y }
}

function dragGrip(event: PointerEvent) {
  if (!shaping || !selected.value) return
  const at = pointer(event)
  resizeElement(selected.value, shaping.box, shaping.grip, { x: at.x + shaping.x, y: at.y + shaping.y }, event.shiftKey, assets.value!)
}

function angle(at: { x: number; y: number }, box: MenuBox): number {
  return (Math.atan2(at.y - box.y - box.height / 2, at.x - box.x - box.width / 2) * 180) / Math.PI
}

function grabTurn(event: PointerEvent) {
  if (event.button !== 0 || !selected.value) return
  take(event)
  const box = elementBox(selected.value, assets.value!)
  turning = { box, offset: elementTurn(selected.value) - angle(pointer(event), box) }
}

function dragTurn(event: PointerEvent) {
  if (!turning || !selected.value) return
  selected.value.tilt = snapTurn(angle(pointer(event), turning.box) + turning.offset, event.shiftKey)
  placeElement(selected.value, turning.box.x, turning.box.y, assets.value!)
}

function setTurn(input: HTMLInputElement) {
  if (!selected.value) return
  const box = elementBox(selected.value, assets.value!)
  const wanted = Number(input.value)
  if (input.value.trim() && Number.isFinite(wanted)) {
    selected.value.tilt = Math.round(Math.min(180, Math.max(-180, wanted)))
    placeElement(selected.value, box.x, box.y, assets.value!)
    commit()
  }
  input.value = String(elementTurn(selected.value))
}

function drop() {
  held = null
  shaping = null
  turning = null
  commit()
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
  commit()
}

function focusSelected() {
  const index = menu.value.elements.indexOf(selected.value as MenuItem)
  const target = index >= 0 ? stage.value?.querySelectorAll<HTMLElement>('.studio__item')[index] : stage.value
  target?.focus({ preventScroll: true })
}

async function insert(item: MenuItem): Promise<boolean> {
  if (full.value) {
    say('The menu is full')
    return false
  }
  menu.value.elements.push(item)
  const added = menu.value.elements[menu.value.elements.length - 1]!
  for (let step = 0; step < MAX_ELEMENTS; step++) {
    const box = elementBox(added, assets.value!)
    const covered = menu.value.elements.some((other) => {
      if (other === added || other.type !== added.type) return false
      const area = elementBox(other, assets.value!)
      return area.x === box.x && area.y === box.y
    })
    if (!covered) break
    placeElement(added, box.x + 8, box.y + 8, assets.value!)
    const moved = elementBox(added, assets.value!)
    if (moved.x === box.x && moved.y === box.y) placeElement(added, step * 8, step * 8, assets.value!)
  }
  selected.value = added
  commit()
  await nextTick()
  focusSelected()
  return true
}

function addChosen(field: HTMLSelectElement) {
  const [type, logo] = field.value.split(' ') as [MenuElementType, string | undefined]
  field.value = ''
  if (!type) return
  const reference = menu.value.elements.find((item) => item.type === 'BUTTON')
  const position = { anchorX: 'CENTER' as const, anchorY: 'CENTER' as const, offsetX: 0, offsetY: 0 }
  const starts: Partial<Record<MenuElementType, Partial<MenuItem>>> = {
    BUTTON: { action: 'SCREENSHOTS', width: 120, height: 20, button_style: reference?.button_style, fill: reference?.fill, color: reference?.color },
    TEXT: { text: 'Hello!', scale: 2 },
    SPRITE: { sprite: SPRITE_CHOICES[0], scale: 3 },
    LOGO: { logo_style: logo, scale: 0.6, text: logo === 'TEXT' ? 'Your text' : undefined }
  }
  void insert(JSON.parse(JSON.stringify({ type, position, ...starts[type] })) as MenuItem)
}

function remove() {
  const index = menu.value.elements.indexOf(selected.value as MenuItem)
  if (index >= 0) menu.value.elements.splice(index, 1)
  selected.value = null
  hovered.value = null
  revision.value++
  commit()
  focusSelected()
}

function duplicate() {
  if (selected.value && !UNIQUE.includes(selected.value.type)) void insert(JSON.parse(JSON.stringify(selected.value)) as MenuItem)
}

async function reorder(direction: number) {
  const { elements } = menu.value
  const item = selected.value as MenuItem
  const from = elements.indexOf(item)
  let to = from + direction
  while (elements[to] && (elements[to]!.type === 'BUTTON') !== (item.type === 'BUTTON')) to += direction
  if (from < 0 || !elements[to]) return
  elements.splice(from, 1)
  elements.splice(to, 0, item)
  revision.value++
  selected.value = elements[to]!
  commit()
  await nextTick()
  focusSelected()
}

function set(key: 'logo_style' | 'button_style' | 'sprite', value: string) {
  if (!selected.value) return
  selected.value[key] = value
  commit()
}

function tint(value: string | undefined, fallback: string): string {
  return value && value.length === 9 ? `#${value.slice(3)}` : fallback
}

function setTint(key: 'fill' | 'color', event: Event) {
  if (!selected.value) return
  const alpha = selected.value[key]?.slice(1, 3) ?? (selected.value.type === 'BOX' ? (key === 'fill' ? '90' : '30') : 'FF')
  selected.value[key] = `#${alpha}${(event.target as HTMLInputElement).value.slice(1).toUpperCase()}`
}

function setEffect(effect: string) {
  menu.value.background.effect = effect
  menu.value.background.effect_color = EFFECT_COLORS[effect]
  menu.value.background.effect_amount = 60
  commit()
}

function say(message: string) {
  note.value = message
  if (noteTimer) clearTimeout(noteTimer)
  noteTimer = setTimeout(() => (note.value = ''), 3000)
}

function inField(event: Event): boolean {
  return event.target instanceof HTMLInputElement || event.target instanceof HTMLSelectElement
}

function shortcut(event: KeyboardEvent) {
  if (inField(event) || !(event.ctrlKey || event.metaKey) || event.altKey) return
  const key = event.key.toLowerCase()
  if (key === 'z') event.shiftKey ? restore(redone.value, undone.value) : restore(undone.value, redone.value)
  else if (key === 'y') restore(redone.value, undone.value)
  else if (key === 'd' && selected.value) duplicate()
  else return
  event.preventDefault()
}

function onCopy(event: ClipboardEvent, cut: boolean) {
  if (inField(event) || !selected.value) return
  clipboard = elementCode(selected.value)
  event.clipboardData?.setData('text/plain', clipboard)
  event.preventDefault()
  if (cut) remove()
}

function copyClicked() {
  if (!selected.value) return
  clipboard = elementCode(selected.value)
  navigator.clipboard?.writeText(clipboard).catch(() => undefined)
  say(`${TYPE_LABELS[selected.value.type]} copied`)
}

function onPaste(event: ClipboardEvent) {
  if (inField(event) || !assets.value) return
  event.preventDefault()
  void paste(event.clipboardData?.getData('text/plain') ?? '')
}

async function pasteClicked() {
  const text = await navigator.clipboard?.readText().catch(() => '')
  await paste(text?.startsWith('PRETUPID-') ? text : clipboard)
}

async function paste(text: string) {
  const item = parseElement(text)
  if (item) {
    if (UNIQUE.includes(item.type) && !missing.value.includes(item.type)) say(`The menu can only have one: ${TYPE_LABELS[item.type]}`)
    else await insert(item)
    return
  }
  const pasted = parseMenu(text)
  if (!pasted) {
    say('The clipboard has nothing for this menu')
    return
  }
  show(pasted)
  commit()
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
  stageWidth.value = stage.value.clientWidth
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

function light(now: number) {
  const context = glow.value?.getContext('2d')
  if (!context || !samples || !stage.value || now - glowTime < GLOW_INTERVAL) return
  glowTime = now
  const crop = 1 - 2 * GLOW_CROP
  for (const layer of stage.value.querySelectorAll('canvas')) {
    const { width, height } = layer
    if (width && height) samples.drawImage(layer, width * GLOW_CROP, height * GLOW_CROP, width * crop, height * crop, 0, 0, ...GLOW_SAMPLES)
  }
  context.globalAlpha = reduced ? 1 : 0.35
  context.drawImage(samples.canvas, 0, 0, GLOW_COLUMNS, GLOW_ROWS)
}

function frame(now: number) {
  request = 0
  if (!painter || !canvas.value) return
  painter.paint(menu.value, canvas.value.width / STAGE_WIDTH, reduced ? 0 : now / 1000, hovered.value)
  light(now)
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
  samples = document.createElement('canvas').getContext('2d')
  if (samples) {
    ;[samples.canvas.width, samples.canvas.height] = GLOW_SAMPLES
    samples.imageSmoothingQuality = 'high'
  }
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
  if (noteTimer) clearTimeout(noteTimer)
})
</script>

<style scoped lang="scss">
.studio {
  position: relative;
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

.studio__glow {
  position: absolute;
  top: -22rem;
  left: 50%;
  z-index: -1;
  width: 100vw;
  max-width: none;
  height: calc(100% + 40rem);
  transform: translateX(-50%);
  image-rendering: pixelated;
  opacity: 0.45;
  filter: saturate(1.5) brightness(1.35);
  mask-image: linear-gradient(transparent, #000 45%, #000 65%, transparent);
  pointer-events: none;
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

.studio__item--button {
  z-index: 1;
}

.studio__stage:focus {
  outline: none;
}

.studio__frame {
  position: absolute;
  z-index: 2;
  pointer-events: none;
}

.studio__grips {
  position: absolute;
  top: 50%;
  left: 50%;
  width: max(100% + 6px, 44px);
  height: max(100% + 6px, 44px);
  transform: translate(-50%, -50%);
}

.studio__grip,
.studio__turn {
  position: absolute;
  width: 10px;
  height: 10px;
  margin: -5px;
  background-color: var(--accent);
  border: 2px solid #15131e;
  pointer-events: auto;
  touch-action: none;

  &::after {
    content: '';
    position: absolute;
    inset: -5px;
  }

  &:hover {
    background-color: #fff;
  }
}

.studio__grip--wide {
  width: 18px;
  margin-inline: -9px;
}

.studio__grip--tall {
  height: 18px;
  margin-block: -9px;
}

.studio__turn {
  top: -28px;
  left: 50%;
  width: 14px;
  height: 14px;
  margin: -7px;
  border-radius: 50%;
  cursor: grab;

  &::before {
    content: '';
    position: absolute;
    top: 100%;
    left: 50%;
    width: 2px;
    height: 16px;
    margin-left: -1px;
    background-color: var(--accent);
    pointer-events: none;
  }

  &:active {
    cursor: grabbing;
  }
}

.studio__turn--below {
  top: calc(100% + 28px);

  &::before {
    top: auto;
    bottom: 100%;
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

.studio__tools--element {
  min-height: 4.4rem;
  padding-top: 0;
}

.studio__color {
  width: 2.6rem;
  height: 2.2rem;
  padding: 0;
  background: none;
  border: none;
  cursor: pointer;
}

.studio__tools .studio__number {
  width: 5rem;
}

.studio__note {
  color: var(--text-secondary);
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
