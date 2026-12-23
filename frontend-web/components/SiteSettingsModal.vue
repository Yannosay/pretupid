<template>
  <div v-if="open" class="modal-overlay" v-backdrop-close="() => $emit('close')">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="site-settings-title">
      <div class="modal__header">
        <h2 id="site-settings-title" class="modal__title">Appearance</h2>
        <button type="button" class="modal__close" aria-label="Close" @click="$emit('close')">×</button>
      </div>

      <div class="modal__section">
        <h3 class="modal__section-title">Theme</h3>
        <div class="themes" role="radiogroup" aria-label="Theme">
          <button
            v-for="option in THEMES"
            :key="option.id"
            type="button"
            role="radio"
            class="theme"
            :class="{ 'theme--active': option.id === selectedTheme }"
            :aria-checked="option.id === selectedTheme"
            @click="chooseTheme(option.id)"
          >
            <span class="theme__swatch" aria-hidden="true">
              <span v-for="color in option.swatch" :key="color" :style="{ backgroundColor: color }"></span>
            </span>
            {{ option.label }}
          </button>
        </div>
      </div>

      <div class="modal__section">
        <h3 class="modal__section-title">Accent</h3>
        <div class="color-presets">
          <button
            v-for="color in presetColors"
            :key="color"
            type="button"
            class="color-preset"
            :class="accent === color ? 'color-preset--selected' : ''"
            :style="{ backgroundColor: color }"
            :aria-label="`Accent ${color}`"
            @click="setAccent(color)"
          />
          <button
            type="button"
            class="color-preset custom-color"
            :class="!presetColors.includes(accent.toLowerCase()) ? 'color-preset--selected' : ''"
            :aria-expanded="customOpen"
            aria-label="Custom accent color"
            @click="customOpen = !customOpen"
          >
            <span v-if="!presetColors.includes(accent.toLowerCase())" class="custom-color__fill" :style="{ backgroundColor: accent }" />
          </button>
        </div>
        <div v-if="customOpen" class="custom-color__panel">
          <ColorPicker :model-value="accent" @update:model-value="setAccent" />
        </div>
      </div>

      <div class="modal__section">
        <h3 class="modal__section-title">Corners</h3>
        <label class="corners">
          <input v-model.number="cornerRadius" type="range" min="0" :max="MAX_RADIUS" class="slider" aria-label="Corner radius" @input="apply" />
          <output>{{ cornerRadius === 0 ? 'Square' : `${cornerRadius} px` }}</output>
        </label>
      </div>

      <button type="button" class="btn modal__sync" @click="syncToApp">Send to launcher</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { vBackdropClose } from '@ui/backdropClose'
import { onMounted, ref } from 'vue'
import ColorPicker from '@ui/ColorPicker.vue'
import { useLauncherBridge } from '~/composables/useLauncherBridge'

defineProps<{
  open: boolean
}>()

defineEmits<{
  (e: 'close'): void
}>()

const { syncSettings } = useLauncherBridge()

const THEMES = [
  { id: 'deepslate', label: 'Deepslate', swatch: ['#15171c', '#1d2026', '#4a515f'] },
  { id: 'obsidian', label: 'Obsidian', swatch: ['#120f18', '#1a1622', '#4c4160'] },
  { id: 'black', label: 'Black', swatch: ['#000000', '#0d0d0f', '#3d3d43'] },
  { id: 'nether', label: 'Nether', swatch: ['#1a1012', '#24171a', '#644047'] },
  { id: 'warped', label: 'Warped', swatch: ['#0d1817', '#14211f', '#3e5d57'] },
  { id: 'light', label: 'Quartz', swatch: ['#eceef2', '#ffffff', '#aeb6c4'] }
]
const MAX_RADIUS = 16
const DEFAULT_RADIUS = 6

const selectedTheme = ref('deepslate')
const accent = ref('#4a9eff')
const customOpen = ref(false)
const cornerRadius = ref(DEFAULT_RADIUS)
const presetColors = ['#4a9eff', '#4aff9e', '#ff6b6b', '#f9ca24', '#a29bfe', '#fd79a8']
const STORAGE_KEY = 'pretupid-site-settings'

function apply() {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  root.style.setProperty('--accent', accent.value)
  root.style.setProperty('--accent-hover', shadeColor(accent.value, -20))
  root.style.setProperty('--accent-text', getContrastYIQ(accent.value))
  root.style.setProperty('--edge-radius', `${cornerRadius.value}px`)

  root.dataset.theme = selectedTheme.value === 'light' ? 'light' : 'dark'
  if (selectedTheme.value === 'light') {
    delete root.dataset.palette
  } else {
    root.dataset.palette = selectedTheme.value
  }

  localStorage.setItem(
    STORAGE_KEY,
    JSON.stringify({ palette: selectedTheme.value, accent: accent.value, cornerRadius: cornerRadius.value })
  )
}

function chooseTheme(id: string) {
  selectedTheme.value = id
  apply()
}

function setAccent(color: string) {
  accent.value = color
  apply()
}

function syncToApp() {
  syncSettings({
    theme: selectedTheme.value === 'light' ? 'light' : 'dark',
    palette: selectedTheme.value === 'light' ? '' : selectedTheme.value,
    accent: accent.value,
    edge: cornerRadius.value
  })
}

function shadeColor(color: string, percent: number) {
  const num = parseInt(color.replace('#', ''), 16)
  const amt = Math.round(2.55 * percent)
  const R = Math.max(0, Math.min(255, (num >> 16) + amt))
  const G = Math.max(0, Math.min(255, ((num >> 8) & 0x00ff) + amt))
  const B = Math.max(0, Math.min(255, (num & 0x0000ff) + amt))
  return `#${(0x1000000 + R * 0x10000 + G * 0x100 + B).toString(16).slice(1)}`
}

function getContrastYIQ(hex: string) {
  const r = parseInt(hex.substring(1, 3), 16)
  const g = parseInt(hex.substring(3, 5), 16)
  const b = parseInt(hex.substring(5, 7), 16)
  return (r * 299 + g * 587 + b * 114) / 1000 >= 128 ? '#000000' : '#ffffff'
}

onMounted(() => {
  if (typeof window === 'undefined') return
  const saved = localStorage.getItem(STORAGE_KEY)
  if (saved) {
    try {
      const parsed = JSON.parse(saved)
      const palette = parsed.palette ?? (parsed.theme === 'light' ? 'light' : 'deepslate')
      if (THEMES.some((option) => option.id === palette)) selectedTheme.value = palette
      if (/^#[0-9a-f]{6}$/i.test(parsed.accent)) accent.value = parsed.accent
      const radius = parsed.corner === 'blocky' ? 0 : Number(parsed.cornerRadius)
      if (Number.isFinite(radius)) cornerRadius.value = Math.min(MAX_RADIUS, Math.max(0, Math.round(radius)))
    } catch {
      void 0
    }
  }
  apply()
})
</script>

<style scoped lang="scss">
@use 'design-system/mixins' as *;

.modal-overlay {
  position: fixed;
  inset: 0;
  background-color: rgba(0, 0, 0, 0.65);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 4000;
  padding: 1rem;
}

.modal {
  width: 100%;
  max-width: 520px;
  max-height: 85vh;
  overflow-y: auto;
  background-color: var(--bg-secondary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  padding: 1.75rem;
  display: flex;
  flex-direction: column;
  gap: 1.5rem;
}

.modal__header {
  padding: 0;
  border: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.modal__title {
  font-size: 1.25rem;
  margin: 0;
}

.modal__close {
  font-size: 1.75rem;
  line-height: 1;
  color: var(--text-secondary);
  background: none;
  border: none;
  cursor: pointer;
}

.modal__close:hover {
  color: var(--text-primary);
}

.modal__section {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.modal__section-title {
  font-family: var(--font-body);
  font-weight: 600;
  font-size: 0.85rem;
  color: var(--text-secondary);
  margin: 0;
}

.themes {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.6rem;
}

.theme {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  padding: 0.5rem;
  font-family: var(--font-ui);
  font-size: 0.875rem;
  text-align: left;
  color: var(--text-primary);
  background-color: transparent;
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  cursor: pointer;

  &:hover {
    border-color: var(--border-strong);
  }
}

.theme--active,
.theme--active:hover {
  border-color: var(--accent);
}

.theme__swatch {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  height: 34px;
  overflow: hidden;
  border: 1px solid var(--border-color);
  border-radius: calc(var(--edge-radius) * 0.6);
}

.color-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
}

.color-preset {
  width: 34px;
  height: 34px;
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  cursor: pointer;
  transition: border-color var(--transition-fast);
}


.color-preset--selected {
  border-color: var(--text-primary);
}

.custom-color {
  position: relative;
  overflow: hidden;
  background: conic-gradient(#ff6b6b, #f9ca24, #4aff9e, #4a9eff, #a29bfe, #fd79a8, #ff6b6b);
}

.custom-color__fill {
  position: absolute;
  inset: 5px;
  border-radius: var(--edge-radius);
  box-shadow: 0 0 0 2px rgba(0, 0, 0, 0.35);
}

.custom-color__panel {
  margin-top: 0.75rem;
  padding: 0.75rem;
  background: var(--bg-tertiary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
}

.corners {
  display: flex;
  align-items: center;
  gap: 1rem;

  .slider {
    flex: 1;
  }

  output {
    min-width: 4rem;
    text-align: right;
    color: var(--text-secondary);
  }
}

.modal__sync {
  align-self: flex-start;
}
</style>
