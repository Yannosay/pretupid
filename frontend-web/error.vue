<template>
  <NuxtLayout>
    <div class="error-page">
      <header class="error-page__header">
        <div>
          <h1 class="error-page__title">{{ title }}</h1>
          <p class="error-page__text">{{ text }}</p>
        </div>
        <button type="button" class="btn btn--large" @click="clearError({ redirect: '/' })">Back to Home</button>
      </header>
      <ClientOnly>
        <BlockPlayground :label="String(code)" @cleared="cleared = true" />
        <template #fallback><div class="error-page__placeholder" /></template>
      </ClientOnly>
    </div>
  </NuxtLayout>
</template>

<script setup lang="ts">
import type { NuxtError } from '#app'
import BlockPlayground from '@ui/BlockPlayground.vue'

const props = defineProps<{ error: NuxtError }>()
const code = computed(() => props.error.status ?? props.error.statusCode ?? 500)
const missing = computed(() => code.value === 404)
const cleared = ref(false)
const title = computed(() => (missing.value ? (cleared.value ? 'Page still not found' : 'Page not found') : 'Something broke'))
const text = computed(() => (missing.value ? 'Maybe it is buried here somewhere.' : 'The page could not be loaded. Try again in a moment.'))

useSeoMeta({ title: () => (missing.value ? 'Page not found — Pretupid' : 'Error — Pretupid'), robots: 'noindex' })
</script>

<style scoped lang="scss">
.error-page {
  display: flex;
  flex-direction: column;
  gap: 2rem;
}

.error-page__header {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 1.25rem;
}

.error-page__title {
  margin: 0 0 0.6rem;
  font-family: var(--font-pixel);
  font-size: calc(3.75rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.error-page__text {
  margin: 0;
  font-size: 1.25rem;
  color: var(--text-secondary);
}

.error-page__placeholder {
  aspect-ratio: 40 / 15;
}
</style>
