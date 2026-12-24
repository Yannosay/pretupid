<template>
  <div class="setting-block">
    <span class="setting-block__label">Theme</span>
    <div class="palettes">
      <button
        v-for="palette in PALETTES"
        :key="palette.value"
        class="palette"
        :class="{ 'palette--active': settings.theme === 'dark' && settings.palette === palette.value }"
        :aria-pressed="settings.theme === 'dark' && settings.palette === palette.value"
        @click="usePalette(palette.value)"
      >
        <span class="palette__preview" :style="{ backgroundColor: palette.swatch[0] }">
          <span :style="{ backgroundColor: palette.swatch[1], borderColor: palette.swatch[2] }" />
          <span :style="{ backgroundColor: settings.accentColor }" />
        </span>
        {{ palette.label }}
      </button>
      <button
        class="palette"
        :class="{ 'palette--active': settings.theme === 'light' }"
        :aria-pressed="settings.theme === 'light'"
        @click="settingsStore.setTheme('light')"
      >
        <span class="palette__preview palette__preview--light">
          <span />
          <span :style="{ backgroundColor: settings.accentColor }" />
        </span>
        Quartz
      </button>
    </div>
  </div>
  <div class="setting-block">
    <span class="setting-block__label">Accent color</span>
    <div class="swatches">
      <button
        v-for="color in accents"
        :key="color"
        class="swatch"
        :style="{ backgroundColor: color }"
        :class="{ 'swatch--active': settings.accentColor.toLowerCase() === color }"
        :aria-label="`Use accent ${color}`"
        @click="settingsStore.setAccentColor(color)"
      />
      <button class="btn btn--secondary btn--small" :aria-expanded="customOpen" @click="customOpen = !customOpen">
        <span class="swatch__dot" :style="{ backgroundColor: settings.accentColor }" />
        Custom
      </button>
    </div>
    <div v-if="customOpen" class="theme-picker__custom">
      <ColorPicker :model-value="settings.accentColor" @update:model-value="settingsStore.setAccentColor" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import ColorPicker from '@ui/ColorPicker.vue'
import { PALETTES, useSettingsStore, type Palette } from '@/stores/settings'

const settingsStore = useSettingsStore()
const settings = computed(() => settingsStore.settings)
const customOpen = ref(false)
const accents = ['#9399f5', '#4a9eff', '#d96bd3', '#f0716c', '#ee8b3a', '#e2b93b', '#4fc36f', '#2fb8a6']

function usePalette(palette: Palette) {
  settingsStore.set('palette', palette)
  settingsStore.setTheme('dark')
}
</script>

<style scoped lang="scss">
.theme-picker__custom {
  max-width: 340px;
}

.palettes {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.6rem;
}

.palette {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  padding: 0.35rem 0.35rem 0.45rem;
  font-size: 0.85rem;
  text-align: center;
  color: var(--text-secondary);
  background-color: var(--bg-tertiary);
  border-radius: var(--edge-radius);

  &:hover {
    color: var(--text-primary);
    background-color: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
  }
}

.palette--active {
  color: var(--text-primary);
  font-weight: 700;
  box-shadow: 0 0 0 3px var(--accent);
}

.palette__preview {
  position: relative;
  display: block;
  height: 46px;
  overflow: hidden;
  border-radius: calc(var(--edge-radius) * 0.6);

  span:first-child {
    position: absolute;
    inset: 9px -1px -1px 26px;
    background-color: #ffffff;
    border: 1px solid #c9d0dc;
  }

  span:last-child {
    position: absolute;
    right: 8px;
    bottom: 7px;
    width: 22px;
    height: 8px;
  }
}

.palette__preview--light {
  background-color: #eceef2;
}

.swatches {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}

.swatch {
  width: 30px;
  height: 30px;
  border-radius: var(--edge-radius);

  &:focus-visible {
    outline: 2px solid var(--text-primary);
    outline-offset: 3px;
  }
}

.swatch--active {
  box-shadow: 0 0 0 2px var(--bg-elevated), 0 0 0 4px var(--text-primary);
}

.swatch__dot {
  width: 12px;
  height: 12px;
  border-radius: calc(var(--edge-radius) / 2);
}
</style>
