<template>
  <Transition name="welcome">
    <div v-if="visible" class="welcome" role="dialog" aria-modal="true" aria-labelledby="welcome-title">
      <div class="welcome__backdrop surface-dark"><HeroBackdrop seed="welcome" /></div>
      <div class="welcome__panel">
        <header class="welcome__header">
          <img src="@shared/branding/pretupid_logo_512x.png" alt="" width="40" height="40" class="welcome__logo" />
          <h1 id="welcome-title" ref="heading" class="welcome__title" tabindex="-1">{{ TITLES[step] }}</h1>
          <ol class="welcome__progress" :aria-label="`Step ${index + 1} of ${steps.length}`">
            <li v-for="(entry, i) in steps" :key="entry" :class="{ 'welcome__mark--done': i <= index }" class="welcome__mark" />
          </ol>
        </header>

        <div class="welcome__body">
          <Transition :name="`page-${transition}`" mode="out-in" :css="transition !== 'none'">
            <div :key="step" class="welcome__step">
              <ThemePicker v-if="step === 'look'" />

              <template v-else-if="step === 'layout'">
                <div class="setting-row">
                  <span class="setting-row__label">Navigation</span>
                  <div class="segmented">
                    <button
                      v-for="option in NAVIGATIONS"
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
                <div v-if="settings.motion === 'full'" class="setting-row">
                  <span class="setting-row__label">Page transitions</span>
                  <div class="segmented">
                    <button
                      v-for="option in PAGE_TRANSITIONS"
                      :key="option.value"
                      class="segmented__option"
                      :class="{ 'segmented__option--active': settings.transition === option.value }"
                      :aria-pressed="settings.transition === option.value"
                      @click="settingsStore.set('transition', option.value)"
                    >
                      {{ option.label }}
                    </button>
                  </div>
                </div>
                <ToggleRow label="Interface animations" :model-value="settings.motion === 'full'" @update:model-value="settingsStore.set('motion', $event ? 'full' : 'reduced')" />
                <ToggleRow label="Hotbar" :model-value="settings.hotbar" @update:model-value="settingsStore.set('hotbar', $event)" />
              </template>

              <template v-else-if="step === 'account'">
                <div v-if="authStore.authenticated && authStore.profile" class="welcome__account">
                  <img :src="`https://mc-heads.net/avatar/${authStore.profile.id}/64`" alt="" width="64" height="64" class="welcome__head" />
                  <span class="welcome__name">{{ authStore.profile.name }}</span>
                </div>
                <template v-else>
                  <p class="welcome__text">Pretupid uses your Microsoft account to start the game and change your skin.</p>
                  <button class="btn btn--large" :disabled="authStore.loading" @click="authStore.login()">
                    <AppIcon name="login" :size="18" />
                    {{ authStore.loading ? 'Waiting for Microsoft' : 'Sign in with Microsoft' }}
                  </button>
                  <div v-if="authStore.error" class="form-error form-error--block">{{ authStore.error }}</div>
                </template>
              </template>

              <div v-else class="option-cards">
                <button class="option-card" @click="modal = 'create'">
                  <AppIcon name="plus" :size="24" />
                  <span class="option-card__title">Create an instance</span>
                </button>
                <button class="option-card" @click="modal = 'import'">
                  <AppIcon name="download" :size="24" />
                  <span class="option-card__title">Import from another launcher</span>
                </button>
                <button class="option-card" @click="finish('/browse?type=modpack')">
                  <AppIcon name="compass" :size="24" />
                  <span class="option-card__title">Browse modpacks</span>
                </button>
              </div>
            </div>
          </Transition>
        </div>

        <footer class="welcome__footer">
          <button v-if="index < steps.length - 1" class="btn btn--ghost" @click="finish()">Skip setup</button>
          <span class="welcome__spacer" />
          <button v-if="index > 0" class="btn btn--secondary" @click="go(-1)">Back</button>
          <button class="btn" @click="go(1)">{{ index === steps.length - 1 ? 'Finish' : 'Next' }}</button>
        </footer>
      </div>
      <CreateInstanceModal v-if="modal === 'create'" @close="modal = null" @created="finish('/library')" />
      <ImportLauncherModal v-if="modal === 'import'" @close="onImportClosed" />
    </div>
  </Transition>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'
import { PAGE_TRANSITIONS } from '@ui/pageTransition'
import AppIcon from '@/components/AppIcon.vue'
import CreateInstanceModal from '@/components/CreateInstanceModal.vue'
import HeroBackdrop from '@/components/HeroBackdrop.vue'
import ImportLauncherModal from '@/components/ImportLauncherModal.vue'
import ThemePicker from '@/components/ThemePicker.vue'
import ToggleRow from '@/components/ToggleRow.vue'
import { useAuthStore } from '@/stores/auth'
import { useInstanceStore } from '@/stores/instances'
import { NAVIGATIONS, useSettingsStore } from '@/stores/settings'

type Step = 'look' | 'layout' | 'account' | 'instance'

const TITLES: Record<Step, string> = {
  look: 'Pick your look',
  layout: 'Set up the window',
  account: 'Your account',
  instance: 'Your first instance'
}

const router = useRouter()
const authStore = useAuthStore()
const instanceStore = useInstanceStore()
const settingsStore = useSettingsStore()
const settings = computed(() => settingsStore.settings)
const transition = computed(() => (settings.value.motion === 'reduced' ? 'none' : settings.value.transition))
const visible = computed(() => !settings.value.setupDone)
const steps = computed<Step[]>(() => (authStore.authenticated ? ['look', 'layout', 'account', 'instance'] : ['look', 'layout', 'account']))
const step = ref<Step>('look')
const index = computed(() => Math.max(0, steps.value.indexOf(step.value)))
const modal = ref<'create' | 'import' | null>(null)
const heading = ref<HTMLElement | null>(null)

function go(direction: 1 | -1) {
  const next = steps.value[index.value + direction]
  if (!next) {
    finish()
    return
  }
  document.documentElement.style.setProperty('--page-direction', String(direction))
  step.value = next
  nextTick(() => heading.value?.focus())
}

function finish(target?: string) {
  modal.value = null
  settingsStore.set('setupDone', true)
  if (target) router.push(target).catch(() => void 0)
}

function onImportClosed() {
  if (instanceStore.instances.length > 0) finish('/library')
  else modal.value = null
}
</script>

<style scoped lang="scss">
.welcome {
  position: fixed;
  inset: 0;
  z-index: 2900;
  display: grid;
  place-items: center;
  padding: 1.5rem;
  background-color: var(--bg-primary);
}

.welcome__backdrop {
  position: absolute;
  inset: 0;
  overflow: hidden;
}

.welcome__panel {
  position: relative;
  display: flex;
  flex-direction: column;
  width: min(760px, 100%);
  height: min(560px, 100%);
  background-color: var(--bg-elevated);
  border: 2px solid var(--border-strong);
  border-radius: var(--edge-radius);
  box-shadow: 10px 10px 0 var(--shadow-color);
}

.welcome__header {
  display: flex;
  align-items: center;
  gap: 1rem;
  padding: 1.5rem 1.75rem 0.75rem;
}

.welcome__logo {
  image-rendering: pixelated;
}

.welcome__title {
  margin: 0;
  font-family: var(--font-pixel);
  font-size: calc(2.5rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
  outline: none;
}

.welcome__progress {
  display: flex;
  gap: 4px;
  margin: 0 0 0 auto;
  padding: 0;
  list-style: none;
}

.welcome__mark {
  width: 22px;
  height: 8px;
  background-color: var(--bg-tertiary);
}

.welcome__mark--done {
  background-color: var(--accent);
}

.welcome__body {
  flex: 1;
  min-height: 0;
  padding: 0.5rem 1.75rem;
  overflow-x: hidden;
  overflow-y: auto;
}

.welcome__step {
  display: flex;
  flex-direction: column;
}

.welcome__step > .btn {
  align-self: flex-start;
}

.welcome__text {
  margin: 0.75rem 0 1.25rem;
}

.welcome__account {
  display: flex;
  align-items: center;
  gap: 1rem;
  margin-top: 0.75rem;
}

.welcome__head {
  image-rendering: pixelated;
}

.welcome__name {
  font-size: 1.4rem;
  font-weight: 700;
}

.option-cards {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-top: 0.75rem;
}

.option-card {
  gap: 0.9rem;
  padding: 1.25rem;
}

.option-card__title {
  font-size: 1rem;
  font-weight: 600;
}

.welcome__footer {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 1rem 1.75rem;
  border-top: 1px solid var(--border-color);
}

.welcome__spacer {
  flex: 1;
}

.welcome-leave-active {
  transition:
    opacity 0.32s ease-in,
    filter 0.32s ease-in,
    transform 0.32s ease-in;
}

.welcome-leave-to {
  opacity: 0;
  filter: blur(16px);
  transform: scale(1.04);
}
</style>
