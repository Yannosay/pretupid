<template>
  <NuxtLayout>
    <NuxtPage :transition="transition" />
  </NuxtLayout>
</template>

<script setup lang="ts">
import { applyPageDirection } from '@ui/pageTransition'

const PAGE_ORDER = ['/', '/features', '/security', '/news', '/download', '/about', '/contact', '/privacy', '/terms']
const pageTransition = usePageTransition()
const transition = computed(() =>
  pageTransition.value === 'none'
    ? false
    : {
        name: `page-${pageTransition.value}`,
        mode: 'out-in' as const,
        onBeforeEnter: () => window.scrollTo({ top: 0, behavior: 'instant' })
      }
)

useRouter().beforeEach((to, from) => {
  if (import.meta.client && to.path !== from.path) applyPageDirection(from.path, to.path, PAGE_ORDER)
})

useHead({
  htmlAttrs: {
    lang: 'en'
  },
  bodyAttrs: {
    class: 'pretupid-body'
  }
})
</script>

<style>
html {
  scroll-behavior: smooth;
}

.pretupid-body {
  min-height: 100vh;
}

::selection {
  background-color: var(--accent);
  color: var(--accent-text);
}
</style>