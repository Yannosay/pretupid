import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { emit } from '@tauri-apps/api/event'
import { invoke } from '@tauri-apps/api/core'
import { getGlobalSettings, saveGlobalSettings } from '@/api'
import type { GlobalSettings } from '@/types'
import { DEFAULT_PAGE_TRANSITION, isPageTransition, type PageTransition } from '@ui/pageTransition'

export type Theme = 'dark' | 'light'
export type Palette = 'amethyst' | 'deepslate' | 'obsidian' | 'black' | 'nether' | 'warped'
export type FontChoice = 'pretupid' | 'minecraft' | 'clean' | 'press-start' | 'custom'
export type Motion = 'full' | 'reduced'
export type Background = 'scenery' | 'image' | 'plain'
export type Navigation = 'top' | 'side'

export const PALETTES: { value: Palette; label: string; swatch: [string, string, string] }[] = [
  { value: 'amethyst', label: 'Amethyst', swatch: ['#211f2e', '#38344d', '#5b5478'] },
  { value: 'deepslate', label: 'Deepslate', swatch: ['#1c1e23', '#32363e', '#565d6b'] },
  { value: 'obsidian', label: 'Obsidian', swatch: ['#110e17', '#272033', '#4c4160'] },
  { value: 'black', label: 'Black', swatch: ['#000000', '#1f1f22', '#45454c'] },
  { value: 'nether', label: 'Nether', swatch: ['#211315', '#41272b', '#6f474d'] },
  { value: 'warped', label: 'Warped', swatch: ['#0f1f1d', '#223c38', '#44695f'] }
]

export const NAVIGATIONS: { value: Navigation; label: string }[] = [
  { value: 'side', label: 'Side bar' },
  { value: 'top', label: 'Top bar' }
]

export const UI_SCALE = { min: 80, max: 130, step: 5 }
export const MAX_EDGE_RADIUS = 16
export const DEFAULT_EDGE_RADIUS = 0
export const DEFAULT_BACKGROUND_DIM = 40

interface SettingsState {
  version: number
  theme: Theme
  palette: Palette
  accentColor: string
  font: FontChoice
  customFontPath: string | null
  edgeRadius: number
  sceneryMotion: boolean
  motion: Motion
  transition: PageTransition
  uiScale: number
  background: Background
  backgroundImage: string | null
  backgroundDim: number
  navigation: Navigation
  hotbar: boolean
  setupDone: boolean
  globalSettings: GlobalSettings
}

type AppearanceKey = Exclude<keyof SettingsState, 'globalSettings' | 'version'>

const SETTINGS_VERSION = 3
const PALETTES_VERSION = 2
const DEFAULT_ACCENT = '#9399f5'
const FIRST_DESIGN = { palette: 'deepslate', accentColor: '#4a9eff', font: 'minecraft', edgeRadius: 6 }

function hexToRgb(hex: string): { r: number; g: number; b: number } {
  const clean = hex.replace('#', '')
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean
  const num = parseInt(full, 16)
  return {
    r: (num >> 16) & 255,
    g: (num >> 8) & 255,
    b: num & 255
  }
}

function luminance(r: number, g: number, b: number): number {
  const a = [r, g, b].map((v) => {
    const s = v / 255
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4)
  })
  return 0.2126 * a[0] + 0.7152 * a[1] + 0.0722 * a[2]
}

function getContrastingText(hex: string): string {
  const { r, g, b } = hexToRgb(hex)
  const lum = luminance(r, g, b)
  return lum > 0.3 ? '#15122b' : '#ffffff'
}

function lighten(hex: string, amount: number): string {
  const { r, g, b } = hexToRgb(hex)
  const toHex = (v: number) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0')
  const mix = (v: number) => toHex(v + (255 - v) * amount)
  return `#${mix(r)}${mix(g)}${mix(b)}`
}

function applySettings(state: SettingsState) {
  const root = document.documentElement

  const accent = state.accentColor
  const accentHover = lighten(accent, 0.16)
  const accentText = getContrastingText(accent)
  const edgeRadius = `${state.edgeRadius}px`

  root.dataset.theme = state.theme
  if (state.theme === 'dark') root.dataset.palette = state.palette
  else delete root.dataset.palette
  root.dataset.motion = state.motion
  root.dataset.transition = state.motion === 'reduced' ? 'none' : state.transition
  root.style.fontSize = `${(16 * state.uiScale) / 100}px`
  root.dataset.font = state.font === 'custom' && !customFontReady ? 'pretupid' : state.font
  if (state.font === 'custom' && state.customFontPath && state.customFontPath !== loadedFontPath) {
    void loadCustomFont(state.customFontPath)
  }
  root.style.setProperty('--accent', accent)
  root.style.setProperty('--accent-hover', accentHover)
  root.style.setProperty('--accent-text', accentText)
  root.style.setProperty('--edge-radius', edgeRadius)
}

const STORAGE_KEY = 'pretupid-settings'
const CUSTOM_FONT_FAMILY = 'PretupidCustom'

let loadedFontPath: string | null = null
let customFontReady = false
let customFontFace: FontFace | null = null

async function loadCustomFont(path: string) {
  loadedFontPath = path
  try {
    const bytes = await invoke<ArrayBuffer>('read_font_file', { path })
    const face = new FontFace(CUSTOM_FONT_FAMILY, bytes)
    await face.load()
    if (customFontFace) document.fonts.delete(customFontFace)
    document.fonts.add(face)
    customFontFace = face
    customFontReady = true
    document.documentElement.dataset.font = 'custom'
  } catch (error) {
    customFontReady = false
    document.documentElement.dataset.font = 'pretupid'
    console.error('[pretupid] custom font failed to load:', error)
  }
}

export function defaultGlobalSettings(): GlobalSettings {
  return {
    default_java_path: null,
    auto_install_java: true,
    show_snapshots: false,
    auto_update_enabled: true,
    hide_while_playing: false,
    backup_worlds: false,
    sandbox_new_instances: false
  }
}

function defaultSettings(): SettingsState {
  return {
    version: SETTINGS_VERSION,
    theme: 'dark',
    palette: 'amethyst',
    accentColor: DEFAULT_ACCENT,
    font: 'pretupid',
    customFontPath: null,
    edgeRadius: DEFAULT_EDGE_RADIUS,
    sceneryMotion: true,
    motion: 'full',
    transition: DEFAULT_PAGE_TRANSITION,
    uiScale: 100,
    background: 'scenery',
    backgroundImage: null,
    backgroundDim: DEFAULT_BACKGROUND_DIM,
    navigation: 'side',
    hotbar: true,
    setupDone: false,
    globalSettings: defaultGlobalSettings()
  }
}

function pick<T>(value: unknown, allowed: readonly T[], fallback: T): T {
  return allowed.includes(value as T) ? (value as T) : fallback
}

function within(value: unknown, min: number, max: number, fallback: number): number {
  return typeof value === 'number' && Number.isFinite(value) ? Math.min(max, Math.max(min, value)) : fallback
}

type StoredSettings = Partial<Record<keyof SettingsState, unknown>>

function upgrade(stored: StoredSettings): StoredSettings {
  const version = typeof stored.version === 'number' ? stored.version : 0
  if (version >= SETTINGS_VERSION) return stored
  const next: StoredSettings = { ...stored, navigation: 'side' }
  if (version >= PALETTES_VERSION) return next
  for (const key of Object.keys(FIRST_DESIGN) as (keyof typeof FIRST_DESIGN)[]) {
    if (next[key] === FIRST_DESIGN[key]) delete next[key]
  }
  return next
}

function normalize(value: unknown): SettingsState {
  const base = defaultSettings()
  if (!value || typeof value !== 'object') return base
  const input = upgrade(value as StoredSettings)
  const text = (entry: unknown) => (typeof entry === 'string' && entry ? entry : null)
  const flag = (entry: unknown, fallback: boolean) => (typeof entry === 'boolean' ? entry : fallback)
  const customFontPath = text(input.customFontPath)
  const backgroundImage = text(input.backgroundImage)
  const font = pick<FontChoice>(input.font, ['pretupid', 'minecraft', 'clean', 'press-start', 'custom'], base.font)
  const background = pick<Background>(input.background, ['scenery', 'image', 'plain'], base.background)
  return {
    version: SETTINGS_VERSION,
    theme: pick<Theme>(input.theme, ['dark', 'light'], base.theme),
    palette: pick(input.palette, PALETTES.map((p) => p.value), base.palette),
    accentColor: /^#[0-9a-f]{6}$/i.test(String(input.accentColor)) ? String(input.accentColor) : base.accentColor,
    font: font === 'custom' && !customFontPath ? 'pretupid' : font,
    customFontPath,
    edgeRadius: within(input.edgeRadius, 0, MAX_EDGE_RADIUS, base.edgeRadius),
    sceneryMotion: flag(input.sceneryMotion, base.sceneryMotion),
    motion: pick<Motion>(input.motion, ['full', 'reduced'], base.motion),
    transition: isPageTransition(input.transition) ? input.transition : base.transition,
    uiScale: within(input.uiScale, UI_SCALE.min, UI_SCALE.max, base.uiScale),
    background: background === 'image' && !backgroundImage ? 'scenery' : background,
    backgroundImage,
    backgroundDim: within(input.backgroundDim, 0, 85, base.backgroundDim),
    navigation: pick<Navigation>(input.navigation, ['top', 'side'], base.navigation),
    hotbar: flag(input.hotbar, base.hotbar),
    setupDone: flag(input.setupDone, true),
    globalSettings: { ...base.globalSettings, ...(input.globalSettings as Partial<GlobalSettings> | undefined) }
  }
}

function loadSettingsFromStorage(): SettingsState {
  try {
    return normalize(JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null'))
  } catch {
    return defaultSettings()
  }
}

let broadcastTimer: number | null = null

function broadcastSettings(state: SettingsState) {
  if (broadcastTimer !== null) {
    window.clearTimeout(broadcastTimer)
  }
  broadcastTimer = window.setTimeout(() => {
    broadcastTimer = null
    emit('settings://changed', state).catch(() => void 0)
  }, 60)
}

export const useSettingsStore = defineStore('settings', () => {
  const settings = ref<SettingsState>(loadSettingsFromStorage())

  watch(
    settings,
    (newSettings) => {
      applySettings(newSettings)
      localStorage.setItem(STORAGE_KEY, JSON.stringify(newSettings))
      broadcastSettings(newSettings)
    },
    { deep: true, immediate: true }
  )

  function set<K extends AppearanceKey>(key: K, value: SettingsState[K]) {
    settings.value[key] = value
  }

  function setTheme(theme: Theme) {
    settings.value.theme = theme
  }

  function setAccentColor(color: string) {
    settings.value.accentColor = color
  }

  function setCustomFontPath(path: string) {
    settings.value.customFontPath = path
    settings.value.font = 'custom'
  }

  function setBackgroundImage(path: string) {
    settings.value.backgroundImage = path
    settings.value.background = 'image'
  }

  function setEdgeRadius(radius: number) {
    settings.value.edgeRadius = Math.min(MAX_EDGE_RADIUS, Math.max(0, radius))
  }

  async function updateGlobalSettings(change: Partial<GlobalSettings>) {
    const previous = settings.value.globalSettings
    const next = { ...previous, ...change }
    settings.value.globalSettings = next
    try {
      await saveGlobalSettings(next)
    } catch (e) {
      settings.value.globalSettings = previous
      throw e
    }
  }

  async function loadGlobalSettings() {
    settings.value.globalSettings = { ...defaultGlobalSettings(), ...(await getGlobalSettings()) }
  }

  async function resetToDefaults() {
    settings.value = { ...defaultSettings(), setupDone: true, globalSettings: settings.value.globalSettings }
    await updateGlobalSettings(defaultGlobalSettings())
  }

  function loadLocalSettings() {
    settings.value = loadSettingsFromStorage()
  }

  function applyExternalSettings(state: unknown) {
    settings.value = normalize(state)
  }

  return {
    settings,
    set,
    setTheme,
    setAccentColor,
    setCustomFontPath,
    setBackgroundImage,
    setEdgeRadius,
    updateGlobalSettings,
    loadGlobalSettings,
    resetToDefaults,
    loadLocalSettings,
    applyExternalSettings
  }
})
