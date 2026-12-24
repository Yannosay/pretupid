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
  text?: string
  sprite?: string
  logo_style?: string
  button_style?: string
  fill?: string
  color?: string
  width?: number
  height?: number
  scale?: number
  tilt?: number
  opacity?: number
  motion?: string
  vertical?: boolean
}

export interface MenuScene {
  backdrop?: string
  top?: string
  bottom?: string
  block?: string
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
const CODE_PREFIX = 'PRETUPID-MENU-1:'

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
  SCREENSHOTS: 'Screenshots'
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
  return item.type === 'SPLASH' ? (scale * 180) / (textWidth(assets, elementText(item)) + 32) : scale
}

function elementSize(item: MenuItem, assets: MenuAssets): [number, number] {
  const scale = item.scale ?? 1
  const text = elementText(item)
  switch (item.type) {
    case 'LOGO':
      if (item.logo_style === 'PRETUPID') return [64 * scale, 64 * scale]
      return item.logo_style === 'TEXT' ? [Math.max(8, textWidth(assets, text, true)) * 4 * scale, 36 * scale] : [256 * scale, 51 * scale]
    case 'SPLASH':
    case 'TEXT':
      return [Math.max(4, textWidth(assets, text)) * textScale(item, assets), 9 * textScale(item, assets)]
    case 'ICONS': {
      const length = ICON_COUNT * 24 - 4
      return item.vertical ? [20, length] : [length, 20]
    }
    case 'ACCOUNT':
      return [Math.min(item.width ?? 150, STAGE_WIDTH / 2 - 116), 74]
    case 'NEWS':
      return [Math.min(item.width ?? 150, STAGE_WIDTH / 2 - 116), 88]
    case 'VERSION':
      return [Math.max(...VERSION_LINES.map((line) => textWidth(assets, line))), 20]
    case 'SPRITE':
      return [16 * (item.scale ?? 2), 16 * (item.scale ?? 2)]
    default:
      return [item.width ?? 200, item.height ?? 20]
  }
}

function resolve(anchor: MenuAnchor, offset: number, size: number, room: number): number {
  const at = anchor === 'START' ? offset : anchor === 'END' ? room - size - offset : Math.floor((room - size) / 2) + offset
  return Math.min(Math.max(0, room - size), Math.max(0, at))
}

export function elementBox(item: MenuItem, assets: MenuAssets): MenuBox {
  const [width, height] = elementSize(item, assets).map((size) => Math.max(1, Math.round(size))) as [number, number]
  return {
    x: resolve(item.position.anchorX, item.position.offsetX, width, STAGE_WIDTH),
    y: resolve(item.position.anchorY, item.position.offsetY, height, STAGE_HEIGHT),
    width,
    height
  }
}

function anchorFor(start: number, size: number, room: number): [MenuAnchor, number] {
  const center = start + size / 2
  if (center < room / 3) return ['START', Math.round(start)]
  if (center > (room * 2) / 3) return ['END', Math.round(room - size - start)]
  return ['CENTER', Math.round(start) - Math.floor((room - size) / 2)]
}

export function placeElement(item: MenuItem, x: number, y: number, assets: MenuAssets) {
  const { width, height } = elementBox(item, assets)
  const left = Math.min(Math.max(0, STAGE_WIDTH - width), Math.max(0, x))
  const top = Math.min(Math.max(0, STAGE_HEIGHT - height), Math.max(0, y))
  const [anchorX, offsetX] = anchorFor(left, width, STAGE_WIDTH)
  const [anchorY, offsetY] = anchorFor(top, height, STAGE_HEIGHT)
  item.position = { anchorX, anchorY, offsetX, offsetY }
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

export function menuCode(menu: MenuPreset): string {
  const bytes = new TextEncoder().encode(JSON.stringify({ background: menu.background, elements: menu.elements }))
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return CODE_PREFIX + btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}
