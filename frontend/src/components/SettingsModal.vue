<template>
  <div v-if="modelValue" class="modal-overlay" v-backdrop-close="close">
    <div class="modal settings" role="dialog" aria-modal="true" aria-label="Settings">
      <nav class="settings__nav" aria-label="Settings sections">
        <h2 class="settings__title">Settings</h2>
        <button
          v-for="entry in sections"
          :key="entry.id"
          class="settings__nav-item"
          :class="{ 'settings__nav-item--active': section === entry.id }"
          :aria-current="section === entry.id ? 'page' : undefined"
          @click="section = entry.id"
        >
          <AppIcon :name="entry.icon" :size="16" />
          {{ entry.label }}
        </button>
        <span v-if="appInfo" class="settings__version">Version {{ appInfo.version }}</span>
      </nav>

      <div class="settings__content">
        <button class="modal__close settings__close" aria-label="Close" @click="close"><AppIcon name="x" :size="18" /></button>

        <template v-if="section === 'appearance'">
          <h3 class="settings__heading">Appearance</h3>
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
            <div v-if="customOpen" class="settings__picker">
              <ColorPicker :model-value="settings.accentColor" @update:model-value="settingsStore.setAccentColor" />
            </div>
          </div>

          <div class="setting-row">
            <label class="setting-row__label" for="setting-corners">Corner radius</label>
            <RangeSlider
              id="setting-corners"
              :model-value="settings.edgeRadius"
              :max="MAX_EDGE_RADIUS"
              :default-value="DEFAULT_EDGE_RADIUS"
              :format="cornerLabel"
              @update:model-value="settingsStore.setEdgeRadius"
            />
          </div>

          <div class="setting-row">
            <label class="setting-row__label" for="setting-scale">Interface size</label>
            <RangeSlider
              id="setting-scale"
              lazy
              :model-value="settings.uiScale"
              :min="UI_SCALE.min"
              :max="UI_SCALE.max"
              :step="UI_SCALE.step"
              :default-value="100"
              :format="percentLabel"
              @update:model-value="settingsStore.set('uiScale', $event)"
            />
          </div>

          <div class="setting-block">
            <span class="setting-block__label">Font</span>
            <div class="segmented">
              <button
                v-for="option in fonts"
                :key="option.value"
                class="segmented__option"
                :class="{ 'segmented__option--active': settings.font === option.value }"
                @click="chooseFont(option.value)"
              >
                {{ option.label }}
              </button>
            </div>
            <span v-if="settings.font === 'custom' && settings.customFontPath" class="setting-row__note">{{ fileName(settings.customFontPath) }}</span>
          </div>

          <ToggleRow
            label="Interface animations"
            :model-value="settings.motion === 'full'"
            @update:model-value="settingsStore.set('motion', $event ? 'full' : 'reduced')"
          />
        </template>

        <template v-else-if="section === 'layout'">
          <h3 class="settings__heading">Layout</h3>
          <div class="setting-block">
            <span class="setting-block__label">Header background</span>
            <div class="segmented">
              <button
                v-for="option in backgrounds"
                :key="option.value"
                class="segmented__option"
                :class="{ 'segmented__option--active': settings.background === option.value }"
                @click="chooseBackground(option.value)"
              >
                {{ option.label }}
              </button>
            </div>
          </div>
          <template v-if="settings.background === 'image' && settings.backgroundImage">
            <div class="setting-row">
              <span class="setting-row__label">{{ fileName(settings.backgroundImage) }}</span>
              <button class="btn btn--secondary btn--small" @click="pickBackground">Change image</button>
            </div>
            <div class="setting-row">
              <label class="setting-row__label" for="setting-dim">Darken image</label>
              <RangeSlider
                id="setting-dim"
                :model-value="settings.backgroundDim"
                :max="85"
                :step="5"
                :default-value="DEFAULT_BACKGROUND_DIM"
                :format="percentLabel"
                @update:model-value="settingsStore.set('backgroundDim', $event)"
              />
            </div>
          </template>
          <ToggleRow
            v-if="settings.background === 'scenery'"
            label="Moving landscape"
            :model-value="settings.sceneryMotion"
            :disabled="settings.motion === 'reduced'"
            @update:model-value="settingsStore.set('sceneryMotion', $event)"
          />
          <div class="setting-row">
            <span class="setting-row__label">Navigation</span>
            <div class="segmented">
              <button
                v-for="option in navigations"
                :key="option.value"
                class="segmented__option"
                :class="{ 'segmented__option--active': settings.navigation === option.value }"
                :aria-pressed="settings.navigation === option.value"
                @click="settingsStore.set('navigation', option.value)"
              >
                {{ option.label }}
              </button>
            </div>
          </div>
          <ToggleRow label="Hotbar" :model-value="settings.hotbar" @update:model-value="settingsStore.set('hotbar', $event)" />
        </template>

        <template v-else-if="section === 'game'">
          <h3 class="settings__heading">Game</h3>
          <ToggleRow label="Back up worlds before playing" :model-value="global.backup_worlds" @update:model-value="saveGlobal({ backup_worlds: $event })" />
          <ToggleRow label="Hide the launcher while playing" :model-value="global.hide_while_playing" @update:model-value="saveGlobal({ hide_while_playing: $event })" />
          <ToggleRow label="Show snapshots and other pre-releases" :model-value="global.show_snapshots" @update:model-value="saveGlobal({ show_snapshots: $event })" />
          <ToggleRow
            v-if="sandboxSupported"
            label="Turn on Sandbox Mode for new instances (Beta)"
            :model-value="global.sandbox_new_instances"
            @update:model-value="saveGlobal({ sandbox_new_instances: $event })"
          />
          <h3 class="settings__heading">Java</h3>
          <ToggleRow label="Install the required Java automatically" :model-value="global.auto_install_java" @update:model-value="saveGlobal({ auto_install_java: $event })" />
          <div class="setting-block">
            <label class="setting-block__label" for="setting-java">Java executable</label>
            <div class="settings__path">
              <input id="setting-java" v-model="javaPath" class="input" placeholder="Automatic" spellcheck="false" @change="saveJava" />
              <button class="btn btn--secondary" @click="pickJava">Browse</button>
              <button v-if="javaPath" class="btn btn--ghost" @click="clearJava">Reset</button>
            </div>
          </div>
        </template>

        <template v-else>
          <h3 class="settings__heading">Updates</h3>
          <ToggleRow label="Check for updates automatically" :model-value="global.auto_update_enabled" @update:model-value="saveGlobal({ auto_update_enabled: $event })" />
          <div class="setting-row">
            <span class="setting-row__label">
              {{ updaterStore.updateAvailable && updaterStore.updateInfo ? `Version ${updaterStore.updateInfo.version} is ready to install` : `Pretupid Launcher ${appInfo?.version ?? ''}` }}
            </span>
            <button
              v-if="updaterStore.updateAvailable"
              class="btn btn--small"
              :disabled="updaterStore.installing"
              @click="updaterStore.installPending()"
            >
              {{ updaterStore.installing ? `Installing ${updaterStore.downloadProgress}%` : 'Install update' }}
            </button>
            <button v-else class="btn btn--secondary btn--small" :disabled="updaterStore.checking" @click="updaterStore.checkForUpdates(true)">
              {{ updaterStore.checking ? 'Checking' : 'Check for updates' }}
            </button>
          </div>
          <h3 class="settings__heading">Legal</h3>
          <div class="settings__links">
            <button v-for="link in LEGAL_LINKS" :key="link.url" class="btn btn--ghost btn--small" @click="openLink(link.url)">{{ link.label }}</button>
          </div>
          <h3 class="settings__heading">Reset</h3>
          <div class="setting-row">
            <span class="setting-row__label">Restore every launcher setting to its default</span>
            <button class="btn btn--danger btn--small" @click="confirmReset = true">Reset settings</button>
          </div>
        </template>
      </div>
    </div>

    <ConfirmDialog
      v-if="confirmReset"
      title="Reset settings"
      message="Appearance, layout, game and update settings return to their defaults. Instances are not changed."
      confirm-label="Reset settings"
      danger
      @cancel="confirmReset = false"
      @confirm="resetSettings"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { open } from '@tauri-apps/plugin-dialog'
import { vBackdropClose } from '@ui/backdropClose'
import ColorPicker from '@ui/ColorPicker.vue'
import RangeSlider from '@ui/RangeSlider.vue'
import AppIcon, { type IconName } from '@/components/AppIcon.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ToggleRow from '@/components/ToggleRow.vue'
import { getAppInfo, openExternalLink, type AppInfo } from '@/api'
import { useEscapeKey } from '@/composables/useEscapeKey'
import { LEGAL_LINKS } from '@/config'
import { useNotificationsStore } from '@/stores/notifications'
import {
  DEFAULT_BACKGROUND_DIM,
  DEFAULT_EDGE_RADIUS,
  MAX_EDGE_RADIUS,
  PALETTES,
  UI_SCALE,
  useSettingsStore,
  type Background,
  type FontChoice,
  type Navigation,
  type Palette
} from '@/stores/settings'
import { useUpdaterStore } from '@/stores/updater'
import type { GlobalSettings } from '@/types'
import { isWindows } from '@/utils/platform'

type Section = 'appearance' | 'layout' | 'game' | 'about'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void }>()

const settingsStore = useSettingsStore()
const updaterStore = useUpdaterStore()
const notifications = useNotificationsStore()

const settings = computed(() => settingsStore.settings)
const global = computed(() => settingsStore.settings.globalSettings)
const section = ref<Section>('appearance')
const customOpen = ref(false)
const confirmReset = ref(false)
const javaPath = ref('')
const appInfo = ref<AppInfo | null>(null)
const sandboxSupported = isWindows()

const sections: { id: Section; label: string; icon: IconName }[] = [
  { id: 'appearance', label: 'Appearance', icon: 'palette' },
  { id: 'layout', label: 'Layout', icon: 'panel' },
  { id: 'game', label: 'Game and Java', icon: 'play' },
  { id: 'about', label: 'Updates and about', icon: 'info' }
]

const accents = ['#9399f5', '#4a9eff', '#d96bd3', '#f0716c', '#ee8b3a', '#e2b93b', '#4fc36f', '#2fb8a6']

const fonts: { value: FontChoice; label: string }[] = [
  { value: 'pretupid', label: 'Pretupid' },
  { value: 'minecraft', label: 'Minecraft' },
  { value: 'clean', label: 'Clean' },
  { value: 'press-start', label: 'Press Start' },
  { value: 'custom', label: 'Custom' }
]

const backgrounds: { value: Background; label: string }[] = [
  { value: 'scenery', label: 'Landscape' },
  { value: 'image', label: 'Own image' },
  { value: 'plain', label: 'None' }
]

const navigations: { value: Navigation; label: string }[] = [
  { value: 'top', label: 'Top bar' },
  { value: 'side', label: 'Side bar' }
]

function cornerLabel(value: number): string {
  return value === 0 ? 'Square' : `${value} px`
}

function percentLabel(value: number): string {
  return `${value}%`
}

function fileName(path: string): string {
  return path.split(/[\\/]/).pop() ?? path
}

function usePalette(palette: Palette) {
  settingsStore.set('palette', palette)
  settingsStore.setTheme('dark')
}

async function pickFile(name: string, extensions: string[]): Promise<string | null> {
  try {
    const selected = await open({ multiple: false, directory: false, filters: extensions.length ? [{ name, extensions }] : undefined })
    return typeof selected === 'string' ? selected : null
  } catch (e) {
    notifications.notifyError('Could not open file picker', String(e))
    return null
  }
}

async function chooseFont(font: FontChoice) {
  if (font !== 'custom') {
    settingsStore.set('font', font)
    return
  }
  const path = await pickFile('Fonts', ['ttf', 'otf', 'woff', 'woff2'])
  if (path) settingsStore.setCustomFontPath(path)
}

async function pickBackground() {
  const path = await pickFile('Images', ['png', 'jpg', 'jpeg', 'webp'])
  if (path) settingsStore.setBackgroundImage(path)
}

async function chooseBackground(background: Background) {
  if (background === 'image' && !settings.value.backgroundImage) await pickBackground()
  else settingsStore.set('background', background)
}

async function saveGlobal(change: Partial<GlobalSettings>) {
  try {
    await settingsStore.updateGlobalSettings(change)
  } catch (e) {
    notifications.notifyError('Could not save settings', String(e))
  }
}

async function saveJava() {
  await saveGlobal({ default_java_path: javaPath.value.trim() || null })
}

async function pickJava() {
  const path = await pickFile('Java', isWindows() ? ['exe'] : [])
  if (!path) return
  javaPath.value = path
  await saveJava()
}

async function clearJava() {
  javaPath.value = ''
  await saveJava()
}

async function openLink(url: string) {
  try {
    await openExternalLink(url)
  } catch (e) {
    notifications.notifyError('Could not open link', String(e))
  }
}

async function resetSettings() {
  confirmReset.value = false
  try {
    await settingsStore.resetToDefaults()
    javaPath.value = ''
    notifications.notifyInfo('Settings reset', 'Every launcher setting is back to its default.')
  } catch (e) {
    notifications.notifyError('Could not reset settings', String(e))
  }
}

function close() {
  emit('update:modelValue', false)
}

useEscapeKey(() => props.modelValue && !confirmReset.value, close)

watch(
  () => props.modelValue,
  async (visible) => {
    if (!visible) return
    try {
      await settingsStore.loadGlobalSettings()
      appInfo.value ??= await getAppInfo()
    } catch (e) {
      notifications.notifyError('Could not load settings', String(e))
    }
    javaPath.value = global.value.default_java_path ?? ''
  },
  { immediate: true }
)
</script>

<style scoped lang="scss">
.settings {
  flex-direction: row;
  max-width: 860px;
  height: min(620px, calc(100vh - 3rem));
}

.settings__nav {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  width: 208px;
  flex-shrink: 0;
  padding: 1.1rem 0.75rem;
  background-color: var(--bg-primary);
}

.settings__title {
  padding: 0 0.6rem 0.9rem;
  font-family: var(--font-pixel);
  font-size: calc(1.875rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.settings__nav-item {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  padding: 0.55rem 0.6rem;
  font-size: 0.92rem;
  text-align: left;
  color: var(--text-secondary);
  border-radius: var(--edge-radius);

  &:hover {
    color: var(--text-primary);
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
  }
}

.settings__nav-item--active {
  font-weight: 600;
  color: var(--accent-text);
  background-color: var(--accent);
  box-shadow: var(--slab);

  &:hover {
    color: var(--accent-text);
    background-color: var(--accent);
  }
}

.settings__version {
  margin-top: auto;
  padding: 0 0.6rem;
  font-size: 0.8rem;
  color: var(--text-dim);
}

.settings__content {
  position: relative;
  flex: 1;
  min-width: 0;
  padding: 1.25rem 1.5rem 1.75rem;
  overflow-y: auto;
}

.settings__close {
  position: absolute;
  top: 0.75rem;
  right: 0.75rem;
}

.settings__heading {
  margin: 0 0 0.35rem;
  font-family: var(--font-pixel);
  font-size: calc(1.875rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;

  &:not(:first-of-type) {
    margin-top: 1.75rem;
  }
}

.settings__picker {
  max-width: 340px;
}

.settings__path {
  display: flex;
  gap: 0.5rem;
}

.settings__links {
  display: flex;
  flex-wrap: wrap;
  margin-left: -0.75rem;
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

@media (max-width: 720px) {
  .settings {
    flex-direction: column;
  }

  .settings__nav {
    flex-direction: row;
    width: auto;
    padding: 0.6rem;
    overflow-x: auto;
    border-right: none;
  }

  .settings__title,
  .settings__version {
    display: none;
  }
}
</style>
