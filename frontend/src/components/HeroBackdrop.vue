<template>
  <img v-if="settings.background === 'image' && image" :src="image" alt="" class="backdrop" />
  <PixelScenery v-else-if="settings.background !== 'plain'" :seed="seed" :moving="moving" :fade="false" />
  <div v-if="settings.background !== 'plain'" class="backdrop__shade" :style="{ opacity: shade }" />
</template>

<script setup lang="ts">
import { computed } from 'vue'
import PixelScenery from '@ui/PixelScenery.vue'
import { useBackgroundImage } from '@/composables/useBackgroundImage'
import { useSettingsStore } from '@/stores/settings'

defineProps<{ seed: string }>()

const settingsStore = useSettingsStore()
const settings = computed(() => settingsStore.settings)
const image = useBackgroundImage()
const moving = computed(() => settings.value.sceneryMotion && settings.value.motion === 'full')
const shade = computed(() => (settings.value.background === 'image' && image.value ? settings.value.backgroundDim / 100 : 0.18))
</script>

<style scoped>
.backdrop {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.backdrop__shade {
  position: absolute;
  inset: 0;
  background-color: #0c0916;
}
</style>
