<template>
  <DemoWindow title="Snapshots" icon="clock">
    <div class="snapshot__entry">
      <div>
        <strong>Before updating 4 projects</strong>
        <span class="snapshot__meta">{{ MODS.length }} mods and their configs</span>
      </div>
      <button type="button" class="btn" :class="{ 'btn--secondary': !updated }" @click="updated = !updated">
        {{ updated ? 'Restore' : 'Update again' }}
      </button>
    </div>
    <p class="snapshot__status" :class="{ 'snapshot__status--broken': updated }" role="status">
      <SiteIcon :name="updated ? 'alert' : 'check'" :size="18" />
      {{ updated ? 'Crashes since the update' : 'Back to how it was' }}
    </p>
    <ul class="snapshot__mods">
      <li v-for="(mod, index) in MODS" :key="mod" class="snapshot__mod" :style="{ '--order': index }">
        <span>{{ mod }}</span>
        <Transition name="snapshot-flip" mode="out-in">
          <span :key="String(updated)" class="snapshot__version" :class="{ 'snapshot__version--new': updated }">{{ updated ? 'New version' : 'Old version' }}</span>
        </Transition>
      </li>
    </ul>
  </DemoWindow>
</template>

<script setup lang="ts">
const MODS = ['Sodium', 'Iris Shaders', 'Lithium', 'Mod Menu']

const updated = ref(true)
</script>

<style scoped lang="scss">
.snapshot__entry {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem 1rem;
  padding: 0.85rem 1rem;
  background-color: var(--well-bg);
  border-radius: var(--edge-radius);
  box-shadow: var(--well);
}

.snapshot__meta {
  display: block;
  color: var(--text-secondary);
}

.snapshot__status {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  margin: 0;
  font-weight: 600;

  .site-icon {
    color: var(--accent);
  }
}

.snapshot__status--broken .site-icon {
  color: var(--warning, #f0b43c);
}

.snapshot__mods {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.snapshot__mod {
  display: flex;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.6rem 1rem;
  background-color: var(--well-bg);
  border-radius: var(--edge-radius);
}

.snapshot__version {
  color: var(--accent);
  font-weight: 600;
}

.snapshot__version--new {
  color: var(--text-secondary);
}

@media (prefers-reduced-motion: no-preference) {
  .snapshot-flip-enter-active,
  .snapshot-flip-leave-active {
    transition: opacity 0.12s linear, transform 0.12s linear;
    transition-delay: calc(var(--order) * 70ms);
  }

  .snapshot-flip-enter-from,
  .snapshot-flip-leave-to {
    opacity: 0;
    transform: scaleY(0.2);
  }
}
</style>
