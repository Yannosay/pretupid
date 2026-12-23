<template>
  <NuxtLayout>
    <div class="error-page">
      <h1 class="error-page__title">{{ missing ? '404' : 'Something broke' }}</h1>
      <p class="error-page__text">{{ missing ? 'Page not found.' : 'The page could not be loaded. Try again in a moment.' }}</p>
      <button type="button" class="btn" @click="clearError({ redirect: '/' })">Back to Home</button>
    </div>
  </NuxtLayout>
</template>

<script setup lang="ts">
import type { NuxtError } from '#app'

const props = defineProps<{ error: NuxtError }>()
const missing = computed(() => (props.error.status ?? props.error.statusCode) === 404)

useSeoMeta({ title: () => (missing.value ? 'Page not found — Pretupid' : 'Error — Pretupid'), robots: 'noindex' })
</script>

<style scoped lang="scss">
.error-page {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
  gap: 1rem;
  min-height: 50vh;
}

.error-page__title {
  margin: 0;
  font-family: var(--font-pixel);
  font-size: calc(6.25rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.error-page__text {
  margin: 0;
  font-size: 1.25rem;
  color: var(--text-secondary);
}
</style>
