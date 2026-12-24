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
  fill?: string
  color?: string
  width?: number
  height?: number
  scale?: number
  stretch_x?: number
  stretch_y?: number
  tilt?: number
  opacity?: number
  motion?: string
  vertical?: boolean
  shadow?: boolean
  bold?: boolean
}

export interface MenuScene {
  backdrop?: string
  top?: string
  bottom?: string
  block?: string
  background_image?: string
  tint?: string
  vignette?: number
  flicker?: boolean
  effect?: string
  effect_color?: string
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
export const MAX_WIDTH = 640
export const MAX_HEIGHT = 400
export const LOGO_STYLES: Record<string, { label: string; width: number; height: number }> = {
  MINECRAFT: { label: 'Minecraft', width: 256, height: 51 },
  WORDMARK: { label: 'Minecraft title', width: 256, height: 44 },
  EDITION: { label: 'Java Edition', width: 128, height: 14 },
  MINCERAFT: { label: 'Minceraft', width: 256, height: 44 },
  REALMS: { label: 'Realms', width: 128, height: 35 },
  PRETUPID: { label: 'Pretupid', width: 64, height: 64 },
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
  SINGLEPLAYER: 'Singleplayer',
  MULTIPLAYER: 'Multiplayer',
  REALMS: 'Minecraft Realms',
  OPTIONS: 'Options...',
  QUIT: 'Quit Game',
  MODS: 'Mods',
  REJOIN: 'Rejoin last server',
  SERVER: 'Join a server',
  WORLD: 'Open a world',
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

export function copyPreset(preset: MenuPreset): MenuPreset {
  return JSON.parse(JSON.stringify(preset)) as MenuPreset
}

export function elementText(item: MenuItem): string {
  if (item.type === 'BUTTON') return item.text?.trim() || ACTION_LABELS[item.action ?? 'SINGLEPLAYER'] || ''
  if (item.type === 'SPLASH') return item.text?.trim() || '100% pure!'
  if (item.type === 'LOGO') return item.text?.trim() || 'Minecraft'
  return item.text ?? 'Text'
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
  return Math.min(Math.max(margin, room - margin), Math.max(margin, start))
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
    if (corner) item.scale = hundredth(limit((scale * factor * start.width) / current.width, 0.25, 12))
    else if (grip.horizontal) item.stretch_x = Math.round(limit(((item.stretch_x ?? 100) * width) / current.width, 10, 500))
    else item.stretch_y = Math.round(limit(((item.stretch_y ?? 100) * height) / current.height, 10, 500))
  } else {
    const keep = corner && (proportional || item.type === 'IMAGE')
    if (grip.horizontal) item.width = Math.round(limit(keep ? start.width * factor : width, PANELS.includes(item.type) ? 90 : MIN_SIZE, MAX_WIDTH))
    if (grip.vertical) item.height = Math.round(limit(keep ? start.height * factor : height, MIN_SIZE, MAX_HEIGHT))
  }
  const resized = elementBox(item, assets)
  const toward = rotated((grip.horizontal * resized.width) / 2, (grip.vertical * resized.height) / 2, turn)
  placeElement(item, Math.round(anchor.x + toward.x - resized.width / 2), Math.round(anchor.y + toward.y - resized.height / 2), assets)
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

export function elementCode(item: MenuItem): string {
  return encode(ELEMENT_PREFIX, item)
}

type Reader = (value: unknown) => unknown

const isRecord = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value)
const oneOf = (...options: string[]): Reader => (value) => (typeof value === 'string' && options.includes(value.toUpperCase()) ? value.toUpperCase() : undefined)
const range = (min: number, max: number): Reader => (value) => (typeof value === 'number' && Number.isFinite(value) ? limit(value, min, max) : undefined)
const words = (length: number): Reader => (value) => (typeof value === 'string' ? value.slice(0, length) : undefined)
const flag: Reader = (value) => (typeof value === 'boolean' ? value : undefined)
const tone: Reader = (value) => (typeof value === 'string' && /^#[0-9a-f]{8}$/i.test(value) ? value.toUpperCase() : undefined)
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
  scale: range(0.25, 12),
  stretch_x: range(10, 500),
  stretch_y: range(10, 500),
  tilt: range(-180, 180),
  opacity: range(5, 100),
  motion: oneOf('NONE', 'FLOAT', 'PULSE', 'SWAY', 'SHAKE'),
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
  const offset = range(-4096, 4096)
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

export function parseElement(code: string): MenuItem | null {
  return readElement(decode(ELEMENT_PREFIX, code))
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
