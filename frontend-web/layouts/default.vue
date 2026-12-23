<template>
  <div class="site-layout">
    <SiteNavbar :clear="atTop && route.path === '/'" @open-settings="settingsOpen = true" />
    <main class="site-main">
      <slot />
    </main>
    <SiteFooter />
    <SiteSettingsModal :open="settingsOpen" @close="settingsOpen = false" />

    <Transition name="scroll-top">
      <button
        v-if="showScrollTop"
        type="button"
        class="scroll-top"
        aria-label="Scroll to top"
        @click="scrollToTop"
      >
        <SiteIcon name="arrow-up" :size="18" />
      </button>
    </Transition>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

const settingsOpen = ref(false)
const showScrollTop = ref(false)
const atTop = ref(true)
const route = useRoute()

function onScroll() {
  showScrollTop.value = window.scrollY > 600
  atTop.value = window.scrollY < 40
}

function scrollToTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

onMounted(() => {
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
})
</script>

<style scoped lang="scss">
@use 'design-system/mixins' as *;

.site-layout {
  --navbar-height: 60px;
  min-height: 100vh;
  overflow-x: clip;
  display: flex;
  flex-direction: column;
  background-color: var(--bg-primary);
  color: var(--text-primary);
  transition: background-color var(--transition-normal), color var(--transition-normal);
}

.site-main {
  flex: 1;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 2rem 1.5rem;
}

.scroll-top {
  position: fixed;
  bottom: 1.5rem;
  right: 1.5rem;
  z-index: 400;
  width: 44px;
  height: 44px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--accent-text);
  background-color: var(--accent);
  border: none;
  box-shadow: var(--slab);
  border-radius: var(--edge-radius);
  cursor: pointer;
  transition: background-color var(--transition-fast);
}

.scroll-top:hover {
  background-color: var(--accent-hover);
}

.scroll-top-enter-active,
.scroll-top-leave-active {
  transition: opacity var(--transition-fast);
}

.scroll-top-enter-from,
.scroll-top-leave-to {
  opacity: 0;
}
</style>