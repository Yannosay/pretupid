<template>
  <section v-if="!failed" ref="sectionRef" class="wardrobe-section" aria-labelledby="wardrobe-title">
    <header class="section-head">
      <h2 id="wardrobe-title" class="section-title">Try on the cosmetics</h2>
      <p class="section-text">These are the hats, wings, pets and emotes in Pretupid Client. All of them are free.</p>
    </header>
    <div class="wardrobe-section__body">
      <LazyWardrobeStage v-if="catalog" :catalog="catalog" />
    </div>
  </section>
</template>

<script setup lang="ts">
import type { WardrobeCatalog } from '~/components/WardrobeStage.vue'

const sectionRef = ref<HTMLElement | null>(null)
const catalog = shallowRef<WardrobeCatalog | null>(null)
const failed = ref(false)
let observer: IntersectionObserver | null = null

async function load() {
  try {
    const canvas = document.createElement('canvas')
    if (!canvas.getContext('webgl2')) {
      throw new Error('WebGL is not available')
    }
    const loaded = await $fetch<WardrobeCatalog>('/api/client/v1/cosmetics/catalog')
    if (!loaded?.wearables?.length) {
      throw new Error('The catalog is empty')
    }
    catalog.value = loaded
  } catch {
    failed.value = true
  }
}

onMounted(() => {
  if (!sectionRef.value) return
  observer = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) {
        observer?.disconnect()
        void load()
      }
    },
    { rootMargin: '600px' }
  )
  observer.observe(sectionRef.value)
})

onBeforeUnmount(() => observer?.disconnect())
</script>

<style scoped lang="scss">
.wardrobe-section {
  display: flex;
  flex-direction: column;
  gap: 2rem;
}

.wardrobe-section__body {
  min-height: 32rem;
}
</style>
