<template>
  <article class="feature">
    <SiteIcon :name="icon" :size="22" class="feature__icon" />
    <h3 class="feature__title">{{ title }}</h3>
    <p class="feature__description">{{ description }}</p>
  </article>
</template>

<script setup lang="ts">
import type { SiteIconName } from '~/components/SiteIcon.vue'

defineProps<{
  icon: SiteIconName
  title: string
  description: string
}>()
</script>

<style scoped lang="scss">
.feature {
  display: grid;
  grid-template-columns: 22px minmax(0, 1fr);
  gap: 0.3rem 0.9rem;
  align-content: start;
}

.feature__icon {
  margin-top: 0.1rem;
  color: var(--accent);
}

.feature__title {
  margin: 0;
  font-size: 1.0625rem;
  line-height: 1.45;
}

.feature__description {
  grid-column: 2;
  margin: 0;
  line-height: 1.55;
  color: var(--text-secondary);
}
</style>
