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
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 0.2rem 1rem;
  align-content: start;
}

.feature__icon {
  box-sizing: border-box;
  grid-row: 1 / span 2;
  width: 44px;
  height: 44px;
  padding: 10px;
  color: var(--accent);
  background-color: var(--well-bg);
  border-radius: var(--edge-radius);
  box-shadow: var(--well);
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
