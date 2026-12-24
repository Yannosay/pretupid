<template>
  <div class="features-page">
    <header class="features-page__header">
      <h1 class="features-page__title">Features</h1>
      <p class="features-page__subtitle">
        Everything in Pretupid Launcher, grouped so you can find what matters to you.
      </p>
      <nav class="features-page__jump" aria-label="Feature groups">
        <a v-for="group in featureGroups" :key="group.id" :href="`#${group.id}`" class="features-page__jump-link">
          {{ group.title }}
        </a>
      </nav>
      <input v-model="search" type="search" class="input features-page__search" placeholder="Search features" aria-label="Search features" @keydown.esc="search = ''" />
    </header>

    <p v-if="!groups.length" class="features-page__group-subtitle" role="status">Nothing found for "{{ search.trim() }}"</p>

    <section v-for="group in groups" :id="group.id" :key="group.id" class="features-page__group">
      <div class="features-page__group-header">
        <h2 class="features-page__group-title">{{ group.title }}</h2>
        <p class="features-page__group-subtitle">{{ group.subtitle }}</p>
      </div>
      <div class="features-page__grid">
        <FeatureCard
          v-for="feature in group.features"
          :key="feature.title"
          :icon="feature.icon"
          :title="feature.title"
          :description="feature.description"
        />
      </div>
    </section>

    <section class="features-page__cta">
      <h2 class="features-page__group-title">Want the details on security?</h2>
      <p class="features-page__group-subtitle">Read exactly how Pretupid protects your account, your files and your PC.</p>
      <div class="features-page__cta-actions">
        <NuxtLink to="/security" class="btn">How we keep you safe</NuxtLink>
        <NuxtLink to="/download" class="btn btn--secondary">Download</NuxtLink>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { featureGroups } from '~/composables/features'

const search = ref('')
const groups = computed(() => {
  const words = search.value.toLowerCase().split(/\s+/).filter(Boolean)
  if (!words.length) return featureGroups
  return featureGroups
    .map((group) => ({
      ...group,
      features: group.features.filter((feature) => {
        const text = `${group.title} ${feature.title} ${feature.description}`.toLowerCase()
        return words.every((word) => text.includes(word))
      })
    }))
    .filter((group) => group.features.length)
})

useSeoMeta({
  title: 'Features — Pretupid Launcher',
  description: 'Fabric, Quilt, Forge and NeoForge support, Modrinth mods with dependencies, one-click updates, crash help and verified downloads.'
})
</script>

<style scoped lang="scss">
.features-page {
  display: flex;
  flex-direction: column;
  gap: 4rem;
}

.features-page__header {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0.75rem;
  max-width: 46rem;
}


.features-page__title {
  font-family: var(--font-pixel);
  font-size: calc(3.75rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
  margin: 0;
}

.features-page__subtitle {
  font-family: var(--font-body);
  font-size: 1.25rem;
  color: var(--text-secondary);
  margin: 0;
}

.features-page__jump {
  display: flex;
  flex-wrap: wrap;
  gap: 0.4rem;
  margin-top: 0.75rem;
}

.features-page__search {
  width: min(100%, 24rem);
}

.features-page__jump-link {
  padding: 0.5rem 0.9rem calc(0.5rem + 3px);
  font-weight: 600;
  color: var(--text-primary);
  text-decoration: none;
  background-color: var(--bg-secondary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);

  &:hover {
    background-color: var(--surface-hover);
  }
}

.features-page__group {
  display: flex;
  flex-direction: column;
  gap: 1.5rem;
  scroll-margin-top: 6rem;
}

.features-page__group-header {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.features-page__group-title {
  margin: 0;
  font-family: var(--font-pixel);
  font-weight: 400;
  font-size: calc(2.5rem * var(--pixel-scale));
  line-height: 1;
}

.features-page__group-subtitle {
  margin: 0;
  font-size: 1.2rem;
  color: var(--text-secondary);
}

.features-page__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr));
  gap: 2rem 2.5rem;
}

.features-page__cta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0.75rem;
  padding: 2.5rem;
  background-color: var(--bg-secondary);
  box-shadow: var(--ledge);
  border-radius: var(--edge-radius);
}

.features-page__cta-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem;
  margin-top: 0.5rem;
}
</style>
