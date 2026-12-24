<template>
  <div class="app-layout" :class="{ 'app-layout--side': settingsStore.settings.navigation === 'side' }">
    <AppNav @open-settings="settingsModalOpen = true" @open-palette="paletteOpen = true" />
    <main class="app-layout__content">
      <div ref="viewRef" class="app-layout__view" :class="{ 'app-layout__view--bleed': bleed }">
        <RouterView v-slot="{ Component, route: viewRoute }">
          <Transition :name="`page-${transition}`" :mode="transition === 'none' ? undefined : 'out-in'" :css="transition !== 'none'" @before-enter="onViewShown">
            <ErrorView v-if="crash" key="crash" :message="crash" @leave="crash = null" />
            <component :is="Component" v-else :key="viewRoute.path" @open-settings="settingsModalOpen = true" />
          </Transition>
        </RouterView>
      </div>
    </main>
    <HotbarDock v-if="dockVisible" class="app-layout__dock" />
    <SettingsModal v-model="settingsModalOpen" />
    <CommandPalette v-if="paletteOpen" @close="paletteOpen = false" @open-settings="settingsModalOpen = true" />
    <LaunchProgressPopup :raised="dockVisible" />
    <CrashDialog />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onErrorCaptured, onMounted, ref, watch } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import AppNav from '@/components/AppNav.vue'
import HotbarDock from '@/components/HotbarDock.vue'
import SettingsModal from '@/components/SettingsModal.vue'
import CommandPalette from '@/components/CommandPalette.vue'
import LaunchProgressPopup from '@/components/LaunchProgressPopup.vue'
import CrashDialog from '@/components/CrashDialog.vue'
import ErrorView from '@/views/ErrorView.vue'
import { useAuthStore } from '@/stores/auth'
import { useInstanceStore } from '@/stores/instances'
import { useSettingsStore } from '@/stores/settings'
import { applyPageDirection } from '@ui/pageTransition'

const settingsStore = useSettingsStore()
const authStore = useAuthStore()
const instanceStore = useInstanceStore()
const settingsModalOpen = ref(false)
const paletteOpen = ref(false)
const dockVisible = computed(() => settingsStore.settings.hotbar && authStore.authenticated && instanceStore.instances.length > 0)

function onKeydown(event: KeyboardEvent) {
  if (!(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return
  if (event.key.toLowerCase() === 'k') {
    event.preventDefault()
    paletteOpen.value = !paletteOpen.value
  } else if (event.key === ',') {
    event.preventDefault()
    settingsModalOpen.value = true
  }
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
const NAVIGATION_ORDER = ['/', '/library', '/instance', '/browse', '/servers', '/screenshots', '/profile']
const route = useRoute()
const viewRef = ref<HTMLElement | null>(null)
const bleed = ref(false)
const crash = ref<string | null>(null)
const transition = computed(() => (settingsStore.settings.motion === 'reduced' ? 'none' : settingsStore.settings.transition))

function onViewShown() {
  bleed.value = !crash.value && route.meta.bleed === true
  viewRef.value?.scrollTo({ top: 0 })
}

const FATAL_ERROR = /^(setup function|render function)$|#runtime-[01]$/

onErrorCaptured((error, _instance, info) => {
  if (!FATAL_ERROR.test(info)) return
  console.error('[pretupid] page crashed:', error)
  crash.value = error instanceof Error ? error.message : String(error)
  return false
})

watch(
  () => route.path,
  (path, previous) => {
    crash.value = null
    applyPageDirection(previous, path, NAVIGATION_ORDER)
  },
  { flush: 'sync' }
)
</script>

<style scoped lang="scss">
.app-layout {
  display: grid;
  grid-template: 'nav' auto 'view' minmax(0, 1fr) 'dock' auto / minmax(0, 1fr);
  height: 100vh;
  overflow: hidden;

  > .nav {
    grid-area: nav;
  }
}

.app-layout--side {
  --notify-top: 14px;
  grid-template: 'nav view' minmax(0, 1fr) 'nav dock' auto / auto minmax(0, 1fr);
}

.app-layout__content {
  position: relative;
  grid-area: view;
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.app-layout__dock {
  grid-area: dock;
  min-width: 0;
}

.app-layout__view {
  flex: 1;
  padding: 1.75rem 2rem 2.5rem;
  overflow-y: auto;
  overflow-x: hidden;
  min-width: 0;
  min-height: 0;
  scrollbar-gutter: stable;
}

.app-layout__view--bleed {
  padding: 0;
}
</style>
