import logoFile from '@client-menu/logos.json'
import presetFile from '@client-menu/presets.json'
import { textWidth, type MenuAssets } from '~/utils/menuAssets'

export type MenuAnchor = 'START' | 'CENTER' | 'END'
export type MenuElementType = 'LOGO' | 'SPLASH' | 'BUTTON' | 'ICONS' | 'ACCOUNT' | 'NEWS' | 'VERSION' | 'TEXT' | 'IMAGE' | 'SPRITE' | 'BOX'

export interface MenuPosition {
  anchorX: MenuAnchor
  anchorY: MenuAnchor
  offsetX: number
  offsetY: number
}

export type MenuColor = string | { argb: string; chroma: boolean }

export interface MenuItem {
  type: MenuElementType
  position: MenuPosition
  action?: string
  target?: string
  text?: string
  sprite?: string
  image?: string
  logo_style?: string
  button_style?: string
  fill?: MenuColor
  color?: MenuColor
  width?: number
  height?: number
  scale?: number
  stretch_x?: number
  stretch_y?: number
  tilt?: number
  opacity?: number
  motion?: string
  hover?: string
  hover_color?: MenuColor
  motion_speed?: number
  motion_strength?: number
  motion_direction?: number
  motion_reverse?: boolean
  motion_offset?: number
  group?: string
  locked?: boolean
  vertical?: boolean
  shadow?: boolean
  bold?: boolean
}

export interface MenuScene {
  backdrop?: string
  top?: MenuColor
  bottom?: MenuColor
  block?: string
  background_image?: string
  tint?: MenuColor
  vignette?: number
  flicker?: boolean
  effect?: string
  effect_color?: MenuColor
  effect_amount?: number
}

export interface MenuPreset {
  id: string
  background: MenuScene
  elements: MenuItem[]
}

export interface MenuBox {
  x: number
  y: number
  width: number
  height: number
}

export const STAGE_WIDTH = 480
export const STAGE_HEIGHT = 270
export const ICON_COUNT = 4
export const MAX_ELEMENTS = 64
export const VERSION_LINES = ['Pretupid Client', 'Minecraft 26.4.1/Fabric']
export const MIN_SIZE = 8
export const MAX_WIDTH = 2560
export const MAX_HEIGHT = 1440
export const MAX_SCALE = 48
export const MAX_STRETCH = 1000
const MAX_OFFSET = 16_384
const TEXT_LOGO = logoFile.pretupid_text
const TEXT_LOGO_SCALE = 4
export const LOGO_STYLES: Record<string, { label: string; width: number; height: number }> = {
  MINECRAFT: { label: 'Minecraft', width: 256, height: 51 },
  WORDMARK: { label: 'Minecraft title', width: 256, height: 44 },
  EDITION: { label: 'Java Edition', width: 128, height: 14 },
  MINCERAFT: { label: 'Minceraft', width: 256, height: 44 },
  REALMS: { label: 'Realms', width: 128, height: 35 },
  PRETUPID: { label: 'Pretupid', width: 64, height: 64 },
  PRETUPID_TEXT: { label: 'Pretupid text', width: TEXT_LOGO.width * TEXT_LOGO_SCALE, height: TEXT_LOGO.height * TEXT_LOGO_SCALE },
  TEXT: { label: 'Your text', width: 0, height: 36 }
}
export const TYPE_LABELS: Record<MenuElementType, string> = {
  LOGO: 'Logo',
  SPLASH: 'Splash text',
  BUTTON: 'Button',
  ICONS: 'Icon buttons',
  ACCOUNT: 'Friends panel',
  NEWS: 'News panel',
  VERSION: 'Version text',
  TEXT: 'Text',
  IMAGE: 'Image',
  SPRITE: 'Game texture',
  BOX: 'Box'
}
const CODE_PREFIX = 'PRETUPID-MENU-1:'
const ELEMENT_PREFIX = 'PRETUPID-PART-1:'
const MAX_CODE_LENGTH = 200_000
const SCALED: MenuElementType[] = ['LOGO', 'SPLASH', 'TEXT', 'SPRITE', 'VERSION']
const PANELS: MenuElementType[] = ['ACCOUNT', 'NEWS']
export const UNIQUE: MenuElementType[] = ['ICONS', ...PANELS]

const source = presetFile as unknown as MenuPreset[] | { presets: MenuPreset[] }
export const menuPresets: MenuPreset[] = Array.isArray(source) ? source : source.presets

export const ACTION_LABELS: Record<string, string> = {
  NONE: 'None',
  SINGLEPLAYER: 'Singleplayer',
  MULTIPLAYER: 'Multiplayer',
  REALMS: 'Minecraft Realms',
  OPTIONS: 'Options...',
  QUIT: 'Quit Game',
  MODS: 'Mods',
  REJOIN: 'Rejoin last server',
  SERVER: 'Join a server',
  WORLD: 'Open a world',
  LAST_WORLD: 'Continue last world',
  LINK: 'Open a link',
  PRETUPID: 'Pretupid menu',
  COSMETICS: 'Cosmetics',
  SKINS: 'Skins',
  FRIENDS: 'Friends',
  NEWS: 'News',
  EDITOR: 'Edit main menu',
  SCREENSHOTS: 'Screenshots',
  GAME_FOLDER: 'Game folder',
  VIDEO: 'Video settings',
  SOUNDS: 'Music and sounds',
  CONTROLS: 'Controls',
  LANGUAGE: 'Language',
  ACCESSIBILITY: 'Accessibility',
  MODULES: 'Modules',
  HUD: 'HUD editor',
  MUSIC: 'Music player'
}

export const HOVER_LABELS: Record<string, string> = {
  STANDARD: 'Standard',
  NONE: 'None',
  GROW: 'Grow',
  SHRINK: 'Shrink',
  LIFT: 'Lift',
  SLIDE: 'Slide',
  TILT: 'Tilt',
  SHAKE: 'Shake',
  OUTLINE: 'Outline',
  COLOR: 'Color'
}

export const MOTION_LABELS: Record<string, string> = {
  NONE: 'None',
  FLOAT: 'Float',
  PULSE: 'Pulse',
  SWAY: 'Sway',
  SHAKE: 'Shake',
  SPIN: 'Spin',
  BOUNCE: 'Bounce'
}

export const NEEDS_TARGET = ['SERVER', 'WORLD', 'LINK']

export function colorCode(color: MenuColor | undefined): string | undefined {
  return typeof color === 'object' ? color.argb : color
}

export function clickAction(item: MenuItem): string {
  return item.action ?? (item.type === 'BUTTON' ? 'SINGLEPLAYER' : 'NONE')
}

export function hoverEffect(item: MenuItem): string {
  if (UNIQUE.includes(item.type)) return 'NONE'
  const effect = item.hover ?? 'STANDARD'
  return effect === 'STANDARD' && item.type !== 'BUTTON' ? (clickAction(item) === 'NONE' ? 'NONE' : 'GROW') : effect
}

function fillText(text: string): string {
  if (!text.includes('{')) return text
  const now = new Date()
  const hour = now.getHours()
  const values: Record<string, string> = {
    '{time}': now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
    '{date}': now.toLocaleDateString([], { dateStyle: 'long' }),
    '{player}': 'Steve',
    '{friends}': '2',
    '{greeting}': hour < 5 || hour >= 18 ? 'Good evening' : hour < 12 ? 'Good morning' : 'Good afternoon'
  }
  return text.replace(/\{(?:time|date|player|friends|greeting)\}/g, (name) => values[name]!)
}

export interface MotionKnob {
  key: 'motion_speed' | 'motion_strength' | 'motion_direction' | 'motion_offset'
  label: string
  min: number
  max: number
  fallback: number
}

const MOTION_KNOBS: MotionKnob[] = [
  { key: 'motion_speed', label: 'Speed %', min: 10, max: 500, fallback: 100 },
  { key: 'motion_strength', label: 'Strength %', min: 10, max: 1000, fallback: 100 },
  { key: 'motion_direction', label: 'Direction', min: -180, max: 180, fallback: 0 },
  { key: 'motion_offset', label: 'Start %', min: 0, max: 100, fallback: 0 }
]

export function moves(item: MenuItem): boolean {
  return !UNIQUE.includes(item.type) && item.type !== 'BUTTON' && item.type !== 'VERSION'
}

export function motionKnobs(item: MenuItem): MotionKnob[] {
  const motion = item.motion ?? 'NONE'
  if (!moves(item) || motion === 'NONE') return []
  return MOTION_KNOBS.filter(({ key }) => (key === 'motion_strength' ? motion !== 'SPIN' : key !== 'motion_direction' || motion === 'FLOAT' || motion === 'BOUNCE'))
}

export function groupMembers(items: MenuItem[], item: MenuItem): MenuItem[] {
  return item.group ? items.filter((other) => other.group === item.group) : [item]
}

export function groupItems(items: MenuItem[], members: MenuItem[]) {
  const used = new Set(items.map((item) => item.group))
  let number = 1
  while (used.has(String(number))) number++
  for (const member of members) member.group = String(number)
  pruneGroups(items)
}

export function pruneGroups(items: MenuItem[]) {
  for (const item of items.filter((candidate) => candidate.group !== undefined && (!candidate.group || groupMembers(items, candidate).length < 2))) delete item.group
}

export function addCopies(items: MenuItem[], copies: MenuItem[]): MenuItem[] {
  const names = copies.map((copy) => copy.group)
  for (const copy of copies) delete copy.group
  const start = items.length
  items.push(...copies)
  const added = items.slice(start)
  for (const name of new Set(names.filter(Boolean))) groupItems(items, added.filter((_, index) => names[index] === name))
  return added
}

export function copyPreset(preset: MenuPreset): MenuPreset {
  return JSON.parse(JSON.stringify(preset)) as MenuPreset
}

export function editButton(menu: MenuPreset): MenuItem {
  const opensEditor = (item: MenuItem) => item.action === 'EDITOR'
  const preset = menuPresets.find((candidate) => candidate.id === menu.id && candidate.elements.some(opensEditor)) ?? menuPresets[0]!
  return copyPreset(preset).elements.find(opensEditor)!
}

export function elementText(item: MenuItem): string {
  const text = fillText(item.text ?? '')
  if (item.type === 'BUTTON') return text.trim() || (clickAction(item) === 'NONE' ? '' : (ACTION_LABELS[clickAction(item)] ?? ''))
  if (item.type === 'SPLASH') return text.trim() || '100% pure!'
  if (item.type === 'LOGO') return text.trim() || 'Minecraft'
  return item.text === undefined ? 'Text' : text
}

export function textScale(item: MenuItem, assets: MenuAssets): number {
  const scale = item.scale ?? 1
  return item.type === 'SPLASH' ? (scale * 180) / (textWidth(assets, elementText(item), item.bold) + 32) : scale
}

function elementSize(item: MenuItem, assets: MenuAssets): [number, number] {
  const scale = item.scale ?? 1
  const text = elementText(item)
  switch (item.type) {
    case 'LOGO': {
      if (item.logo_style === 'IMAGE') return [200 * scale, 60 * scale]
      if (item.logo_style === 'TEXT') return [Math.max(8, textWidth(assets, text, true)) * 4 * scale, 36 * scale]
      const { width, height } = LOGO_STYLES[item.logo_style ?? 'MINECRAFT'] ?? LOGO_STYLES.MINECRAFT!
      return [width * scale, height * scale]
    }
    case 'SPLASH':
    case 'TEXT':
      return [Math.max(4, textWidth(assets, text, item.bold)) * textScale(item, assets), 9 * textScale(item, assets)]
    case 'ICONS': {
      const length = ICON_COUNT * 24 - 4
      return item.vertical ? [20, length] : [length, 20]
    }
    case 'ACCOUNT':
      return [Math.min(item.width ?? 150, STAGE_WIDTH / 2 - 116), 74]
    case 'NEWS':
      return [Math.min(item.width ?? 150, STAGE_WIDTH / 2 - 116), 88]
    case 'VERSION':
      return [Math.max(...VERSION_LINES.map((line) => textWidth(assets, line))) * scale, 20 * scale]
    case 'SPRITE': {
      const size = 16 * (item.scale ?? 2)
      const image = assets.sprites[item.sprite ?? 'item/diamond']
      const longest = image ? Math.max(image.width, image.height) : 1
      return image ? [(size * image.width) / longest, (size * image.height) / longest] : [size, size]
    }
    case 'BUTTON':
      return [item.width ?? 200, item.height ?? 20]
    default:
      return [item.width ?? 120, item.height ?? 80]
  }
}

function clampStart(start: number, room: number, margin: number): number {
  const end = room - margin
  return Math.min(Math.max(margin, end), Math.max(Math.min(margin, end), start))
}

function resolve(anchor: MenuAnchor, offset: number, size: number, room: number, margin: number): number {
  const at = anchor === 'START' ? offset : anchor === 'END' ? room - size - offset : Math.trunc((room - size) / 2) + offset
  return clampStart(at, room - size, margin)
}

export function turns(item: MenuItem): boolean {
  return !UNIQUE.includes(item.type)
}

export function elementTurn(item: MenuItem): number {
  return turns(item) ? (item.tilt ?? (item.type === 'SPLASH' ? -20 : 0)) : 0
}

function margins(width: number, height: number, turn: number): [number, number] {
  if (turn === 0) return [0, 0]
  const cos = Math.abs(Math.cos((turn * Math.PI) / 180))
  const sin = Math.abs(Math.sin((turn * Math.PI) / 180))
  return [Math.ceil((width * cos + height * sin - width) / 2 - 0.01), Math.ceil((height * cos + width * sin - height) / 2 - 0.01)]
}

export function elementBox(item: MenuItem, assets: MenuAssets): MenuBox {
  let [width, height] = elementSize(item, assets).map((size) => Math.round(size)) as [number, number]
  if (SCALED.includes(item.type)) {
    width = Math.round((width * (item.stretch_x ?? 100)) / 100)
    height = Math.round((height * (item.stretch_y ?? 100)) / 100)
  }
  width = Math.max(1, width)
  height = Math.max(1, height)
  const [marginX, marginY] = margins(width, height, elementTurn(item))
  return {
    x: resolve(item.position.anchorX, item.position.offsetX, width, STAGE_WIDTH, marginX),
    y: resolve(item.position.anchorY, item.position.offsetY, height, STAGE_HEIGHT, marginY),
    width,
    height
  }
}

export function envelope(item: MenuItem, assets: MenuAssets): MenuBox {
  const box = elementBox(item, assets)
  const [marginX, marginY] = margins(box.width, box.height, elementTurn(item))
  return { x: box.x - marginX, y: box.y - marginY, width: box.width + 2 * marginX, height: box.height + 2 * marginY }
}

function anchorFor(start: number, size: number, room: number): [MenuAnchor, number] {
  const center = start + size / 2
  if (center < room / 3) return ['START', Math.round(start)]
  if (center > (room * 2) / 3) return ['END', Math.round(room - size - start)]
  return ['CENTER', Math.round(start) - Math.trunc((room - size) / 2)]
}

export function placeElement(item: MenuItem, x: number, y: number, assets: MenuAssets) {
  const { width, height } = elementBox(item, assets)
  const [marginX, marginY] = margins(width, height, elementTurn(item))
  const [anchorX, offsetX] = anchorFor(clampStart(x, STAGE_WIDTH - width, marginX), width, STAGE_WIDTH)
  const [anchorY, offsetY] = anchorFor(clampStart(y, STAGE_HEIGHT - height, marginY), height, STAGE_HEIGHT)
  item.position = { anchorX, anchorY, offsetX, offsetY }
}

export function union(items: MenuItem[], assets: MenuAssets): MenuBox {
  const boxes = items.map((item) => envelope(item, assets))
  const x = Math.min(...boxes.map((box) => box.x))
  const y = Math.min(...boxes.map((box) => box.y))
  return { x, y, width: Math.max(...boxes.map((box) => box.x + box.width)) - x, height: Math.max(...boxes.map((box) => box.y + box.height)) - y }
}

export type MenuStarts = { item: MenuItem; box: MenuBox }[]

export function startsOf(items: MenuItem[], assets: MenuAssets): MenuStarts {
  return items.map((item) => ({ item, box: elementBox(item, assets) }))
}

export function shiftElements(starts: MenuStarts, dx: number, dy: number, assets: MenuAssets) {
  const move = (x: number, y: number) => {
    for (const { item, box } of starts) placeElement(item, box.x + x, box.y + y, assets)
  }
  const closer = (wanted: number, reached: number) => (Math.abs(reached) < Math.abs(wanted) ? reached : wanted)
  move(dx, dy)
  let x = dx
  let y = dy
  for (const { item, box } of starts) {
    const now = elementBox(item, assets)
    x = closer(x, now.x - box.x)
    y = closer(y, now.y - box.y)
  }
  if (x !== dx || y !== dy) move(x, y)
}

export function alignElements(items: MenuItem[], axis: 'x' | 'y', at: number, assets: MenuAssets) {
  const size = axis === 'x' ? 'width' : 'height'
  const area = union(items, assets)
  for (const item of items) {
    if (item.locked) continue
    const box = elementBox(item, assets)
    const outer = envelope(item, assets)
    const moved = { ...box, [axis]: Math.round(area[axis] + (area[size] - outer[size]) * at + box[axis] - outer[axis]) }
    placeElement(item, moved.x, moved.y, assets)
  }
}

export function spaceElements(items: MenuItem[], axis: 'x' | 'y', assets: MenuAssets) {
  const size = axis === 'x' ? 'width' : 'height'
  const movable = items.filter((item) => !item.locked).map((item) => ({ item, box: elementBox(item, assets), outer: envelope(item, assets) }))
  if (movable.length < 3) return
  const area = union(movable.map(({ item }) => item), assets)
  const gap = (area[size] - movable.reduce((sum, { outer }) => sum + outer[size], 0)) / (movable.length - 1)
  let at = area[axis]
  for (const { item, box, outer } of movable.sort((a, b) => a.outer[axis] + a.outer[size] / 2 - b.outer[axis] - b.outer[size] / 2)) {
    const moved = { ...box, [axis]: Math.round(at + box[axis] - outer[axis]) }
    placeElement(item, moved.x, moved.y, assets)
    at += outer[size] + gap
  }
}

export interface Grip {
  horizontal: number
  vertical: number
}

const EDGES: Grip[] = [
  { horizontal: -1, vertical: 0 },
  { horizontal: 1, vertical: 0 }
]
const ALL_GRIPS: Grip[] = [
  ...EDGES,
  { horizontal: 0, vertical: -1 },
  { horizontal: 0, vertical: 1 },
  { horizontal: -1, vertical: -1 },
  { horizontal: 1, vertical: -1 },
  { horizontal: -1, vertical: 1 },
  { horizontal: 1, vertical: 1 }
]

export function gripsFor(item: MenuItem): Grip[] {
  if (PANELS.includes(item.type)) return EDGES
  return item.type === 'ICONS' ? [] : ALL_GRIPS
}

function rotated(x: number, y: number, turn: number): { x: number; y: number } {
  const radians = (turn * Math.PI) / 180
  return { x: x * Math.cos(radians) - y * Math.sin(radians), y: x * Math.sin(radians) + y * Math.cos(radians) }
}

export function gripPoint(box: MenuBox, turn: number, grip: Grip): { x: number; y: number } {
  const offset = rotated((grip.horizontal * box.width) / 2, (grip.vertical * box.height) / 2, turn)
  return { x: box.x + box.width / 2 + offset.x, y: box.y + box.height / 2 + offset.y }
}

const limit = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value))
const hundredth = (value: number) => Math.round(value * 100) / 100

export function resizeElement(item: MenuItem, start: MenuBox, grip: Grip, at: { x: number; y: number }, proportional: boolean, assets: MenuAssets) {
  const turn = elementTurn(item)
  const anchor = gripPoint(start, turn, { horizontal: -grip.horizontal, vertical: -grip.vertical })
  const reach = rotated(at.x - anchor.x, at.y - anchor.y, -turn)
  const width = grip.horizontal ? Math.max(1, grip.horizontal * reach.x) : start.width
  const height = grip.vertical ? Math.max(1, grip.vertical * reach.y) : start.height
  const corner = grip.horizontal !== 0 && grip.vertical !== 0
  const factor = Math.max(width / start.width, height / start.height)
  if (SCALED.includes(item.type)) {
    const current = elementBox(item, assets)
    const scale = item.scale ?? (item.type === 'SPRITE' ? 2 : 1)
    if (corner) item.scale = hundredth(limit((scale * factor * start.width) / current.width, 0.25, MAX_SCALE))
    else if (grip.horizontal) item.stretch_x = Math.round(limit(((item.stretch_x ?? 100) * width) / current.width, 10, MAX_STRETCH))
    else item.stretch_y = Math.round(limit(((item.stretch_y ?? 100) * height) / current.height, 10, MAX_STRETCH))
  } else {
    const keep = corner && (proportional || item.type === 'IMAGE')
    if (grip.horizontal) item.width = Math.round(limit(keep ? start.width * factor : width, PANELS.includes(item.type) ? 90 : MIN_SIZE, MAX_WIDTH))
    if (grip.vertical) item.height = Math.round(limit(keep ? start.height * factor : height, MIN_SIZE, MAX_HEIGHT))
  }
  const resized = elementBox(item, assets)
  const toward = rotated((grip.horizontal * resized.width) / 2, (grip.vertical * resized.height) / 2, turn)
  placeElement(item, Math.round(anchor.x + toward.x - resized.width / 2), Math.round(anchor.y + toward.y - resized.height / 2), assets)
}

export function resetSize(item: MenuItem, assets: MenuAssets) {
  const before = elementBox(item, assets)
  for (const key of ['width', 'height', 'scale', 'stretch_x', 'stretch_y'] as const) delete item[key]
  if (item.type === 'SPRITE') {
    const image = assets.sprites[item.sprite ?? 'item/diamond']
    if (image) item.scale = hundredth(limit(Math.max(image.width, image.height) / 16, 0.25, MAX_SCALE))
  }
  const after = elementBox(item, assets)
  placeElement(item, Math.round(before.x + (before.width - after.width) / 2), Math.round(before.y + (before.height - after.height) / 2), assets)
}

export type SizeKey = 'width' | 'height' | 'scale'

export function sizeKeys(item: MenuItem): SizeKey[] {
  if (item.type === 'ICONS') return []
  return SCALED.includes(item.type) ? ['scale'] : PANELS.includes(item.type) ? ['width'] : ['width', 'height']
}

export function setSize(item: MenuItem, key: SizeKey, value: number) {
  item[key] = key === 'scale' ? hundredth(limit(value, 0.25, MAX_SCALE)) : Math.round(limit(value, PANELS.includes(item.type) ? 90 : MIN_SIZE, key === 'width' ? MAX_WIDTH : MAX_HEIGHT))
}

export function sizeValue(item: MenuItem, key: SizeKey, assets: MenuAssets): number {
  return key === 'scale' ? (item.scale ?? (item.type === 'SPRITE' ? 2 : 1)) : (item[key] ?? Math.round(elementBox(item, assets)[key]))
}

export function snapTurn(wanted: number, steps: boolean): number {
  const nearest = Math.round(wanted / 15) * 15
  const turn = steps || (nearest % 45 === 0 && Math.abs(wanted - nearest) <= 3) ? nearest : wanted
  const wrapped = Math.round(turn - 360 * Math.round(turn / 360))
  return wrapped === 0 ? 0 : wrapped
}

export function snap(value: number, size: number, room: number, targets: number[]): { value: number; guide: number | null } {
  let best = value
  let guide: number | null = null
  let distance = 4
  for (const target of [room / 2, ...targets]) {
    for (const edge of [0, size / 2, size]) {
      const gap = Math.abs(value + edge - target)
      if (gap < distance) {
        distance = gap
        best = target - edge
        guide = target
      }
    }
  }
  return { value: best, guide }
}

function encode(prefix: string, value: unknown): string {
  let binary = ''
  for (const byte of new TextEncoder().encode(JSON.stringify(value))) binary += String.fromCharCode(byte)
  return prefix + btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function decode(prefix: string, code: string): Record<string, unknown> | null {
  const trimmed = code.trim()
  if (!trimmed.startsWith(prefix) || trimmed.length > MAX_CODE_LENGTH) return null
  try {
    const binary = atob(trimmed.slice(prefix.length).replace(/-/g, '+').replace(/_/g, '/'))
    const value: unknown = JSON.parse(new TextDecoder().decode(Uint8Array.from(binary, (character) => character.charCodeAt(0))))
    return isRecord(value) ? value : null
  } catch {
    return null
  }
}

export function menuCode(menu: MenuPreset): string {
  return encode(CODE_PREFIX, { background: menu.background, elements: menu.elements })
}

export function elementsCode(items: MenuItem[]): string {
  return encode(ELEMENT_PREFIX, items.length === 1 ? items[0] : { elements: items })
}

type Reader = (value: unknown) => unknown

const isRecord = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value)
const oneOf = (...options: string[]): Reader => (value) => (typeof value === 'string' && options.includes(value.toUpperCase()) ? value.toUpperCase() : undefined)
const range = (min: number, max: number): Reader => (value) => (typeof value === 'number' && Number.isFinite(value) ? limit(value, min, max) : undefined)
const words = (length: number): Reader => (value) => (typeof value === 'string' ? value.slice(0, length) : undefined)
const flag: Reader = (value) => (typeof value === 'boolean' ? value : undefined)
const tone: Reader = (value) => {
  const argb = isRecord(value) ? value.argb : value
  if (typeof argb !== 'string' || !/^#[0-9a-f]{8}$/i.test(argb)) return undefined
  return isRecord(value) && value.chroma === true ? { argb: argb.toUpperCase(), chroma: true } : argb.toUpperCase()
}
const texture: Reader = (value) => (typeof value === 'string' && /^[a-z0-9_/]{0,80}$/.test(value) ? value : undefined)

const ITEM_READERS: Record<string, Reader> = {
  action: oneOf(...Object.keys(ACTION_LABELS)),
  target: words(253),
  text: words(80),
  sprite: texture,
  image: words(80),
  logo_style: oneOf(...Object.keys(LOGO_STYLES), 'IMAGE'),
  button_style: oneOf('VANILLA', 'SLAB', 'GLASS', 'OUTLINE', 'CLASSIC', 'PLAIN', 'IMAGE'),
  fill: tone,
  color: tone,
  width: range(MIN_SIZE, MAX_WIDTH),
  height: range(MIN_SIZE, MAX_HEIGHT),
  scale: range(0.25, MAX_SCALE),
  stretch_x: range(10, MAX_STRETCH),
  stretch_y: range(10, MAX_STRETCH),
  tilt: range(-180, 180),
  opacity: range(5, 100),
  motion: oneOf(...Object.keys(MOTION_LABELS)),
  hover: oneOf(...Object.keys(HOVER_LABELS)),
  hover_color: tone,
  motion_speed: range(10, 500),
  motion_strength: range(10, 1000),
  motion_direction: range(-180, 180),
  motion_reverse: flag,
  motion_offset: range(0, 100),
  group: words(12),
  locked: flag,
  vertical: flag,
  shadow: flag,
  bold: flag
}

const SCENE_READERS: Record<string, Reader> = {
  backdrop: oneOf('PANORAMA', 'COLOR', 'BLOCK', 'IMAGE'),
  top: tone,
  bottom: tone,
  block: texture,
  background_image: words(80),
  tint: tone,
  vignette: range(0, 100),
  flicker: flag,
  effect: oneOf('NONE', 'FIREFLIES', 'SNOW', 'RAIN', 'EMBERS', 'HEARTS', 'PETALS', 'BUBBLES', 'STARS', 'FOG'),
  effect_color: tone,
  effect_amount: range(5, 160)
}

function read(source: Record<string, unknown>, readers: Record<string, Reader>): Record<string, unknown> {
  const result: Record<string, unknown> = {}
  for (const [key, reader] of Object.entries(readers)) {
    const value = Object.hasOwn(source, key) ? reader(source[key]) : undefined
    if (value !== undefined) result[key] = value
  }
  return result
}

function readElement(value: unknown): MenuItem | null {
  if (!isRecord(value) || typeof value.type !== 'string') return null
  const type = value.type.toUpperCase()
  if (!Object.hasOwn(TYPE_LABELS, type)) return null
  const place = isRecord(value.position) ? value.position : {}
  const anchor = oneOf('START', 'CENTER', 'END')
  const offset = range(-MAX_OFFSET, MAX_OFFSET)
  return {
    ...read(value, ITEM_READERS),
    type: type as MenuElementType,
    position: {
      anchorX: (anchor(place.anchorX) ?? 'CENTER') as MenuAnchor,
      anchorY: (anchor(place.anchorY) ?? 'CENTER') as MenuAnchor,
      offsetX: Math.trunc((offset(place.offsetX) ?? 0) as number),
      offsetY: Math.trunc((offset(place.offsetY) ?? 0) as number)
    }
  }
}

export function parseElements(code: string): MenuItem[] {
  const source = decode(ELEMENT_PREFIX, code)
  const values: unknown[] = Array.isArray(source?.elements) ? source.elements.slice(0, MAX_ELEMENTS) : [source]
  return values.map(readElement).filter((item) => item !== null)
}

export function parseMenu(code: string): MenuPreset | null {
  const value = decode(CODE_PREFIX, code)
  if (!value || !Array.isArray(value.elements)) return null
  const elements: MenuItem[] = []
  for (const entry of value.elements) {
    const item = readElement(entry)
    if (item && elements.length < MAX_ELEMENTS && !(UNIQUE.includes(item.type) && elements.some((other) => other.type === item.type))) elements.push(item)
  }
  return { id: 'custom', background: read(isRecord(value.background) ? value.background : {}, SCENE_READERS) as MenuScene, elements }
}
