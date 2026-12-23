<template>
  <div class="app-layout" :style="sidebarWidth">
    <SidebarNav @open-settings="settingsModalOpen = true" @open-palette="paletteOpen = true" />
    <main class="app-layout__content">
      <div ref="viewRef" class="app-layout__view" :class="{ 'app-layout__view--bleed': route.meta.bleed }">
        <RouterView v-slot="{ Component, route: viewRoute }">
          <component :is="Component" :key="viewRoute.path" @open-settings="settingsModalOpen = true" />
        </RouterView>
      </div>
    </main>
    <SettingsModal v-model="settingsModalOpen" />
    <CommandPalette v-if="paletteOpen" @close="paletteOpen = false" @open-settings="settingsModalOpen = true" />
    <LaunchProgressPopup />
    <CrashDialog />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import SidebarNav from '@/components/SidebarNav.vue'
import SettingsModal from '@/components/SettingsModal.vue'
import CommandPalette from '@/components/CommandPalette.vue'
import LaunchProgressPopup from '@/components/LaunchProgressPopup.vue'
import CrashDialog from '@/components/CrashDialog.vue'
import { useSettingsStore } from '@/stores/settings'

const settingsStore = useSettingsStore()
const settingsModalOpen = ref(false)
const paletteOpen = ref(false)
const sidebarWidth = computed(() => (settingsStore.settings.sidebarCompact ? { '--sidebar-width': '64px' } : undefined))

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
const route = useRoute()
const viewRef = ref<HTMLElement | null>(null)

watch(
  () => route.path,
  () => {
    viewRef.value?.scrollTo({ top: 0 })
  }
)
</script>

<style scoped lang="scss">
.app-layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

.app-layout__content {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  position: relative;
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
