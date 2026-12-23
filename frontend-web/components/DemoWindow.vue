<template>
  <div class="demo" role="group" :aria-label="title">
    <div class="demo__bar">
      <SiteIcon :name="icon" :size="18" />
      <span>{{ title }}</span>
    </div>
    <div class="demo__body">
      <slot />
    </div>
  </div>
</template>

<script setup lang="ts">
import type { SiteIconName } from '~/components/SiteIcon.vue'

defineProps<{ title: string; icon: SiteIconName }>()
</script>

<style scoped lang="scss">
.demo {
  min-width: 0;
  background-color: var(--bg-secondary);
  border-top: 3px solid var(--accent);
  border-radius: var(--edge-radius);
  box-shadow: 8px 8px 0 var(--shadow-color);
}

.demo__bar {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.85rem 1.25rem;
  font-weight: 700;
  border-bottom: 2px solid var(--bg-primary);

  .site-icon {
    color: var(--accent);
  }
}

.demo__body {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  padding: 1.25rem;
}
</style>
