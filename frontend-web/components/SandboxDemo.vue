<template>
  <DemoWindow title="Sandbox Mode (Beta)" icon="shield">
    <button type="button" role="switch" class="sandbox__switch" :aria-checked="enabled" @click="enabled = !enabled">
      <span>Run this instance in a sandbox</span>
      <span class="sandbox__track" :class="{ 'sandbox__track--on': enabled }"><span class="sandbox__knob" /></span>
    </button>
    <ul class="sandbox__list" aria-label="What mods can reach" aria-live="polite">
      <li v-for="target in targets" :key="target.label" class="sandbox__target" :class="{ 'sandbox__target--blocked': isBlocked(target) }">
        <SiteIcon :name="target.icon" :size="20" />
        <span class="sandbox__label">{{ target.label }}</span>
        <span class="sandbox__state">
          <SiteIcon :name="isBlocked(target) ? 'lock' : target.own ? 'check' : 'alert'" :size="16" />
          {{ isBlocked(target) ? 'Blocked' : 'Mods can reach it' }}
        </span>
      </li>
    </ul>
  </DemoWindow>
</template>

<script setup lang="ts">
import type { SiteIconName } from '~/components/SiteIcon.vue'

interface Target {
  label: string
  icon: SiteIconName
  own?: boolean
}

const targets: Target[] = [
  { label: 'Your documents', icon: 'folder' },
  { label: 'Browser logins', icon: 'key' },
  { label: 'Other programs', icon: 'terminal' },
  { label: 'This instance', icon: 'box', own: true }
]

const enabled = ref(false)

function isBlocked(target: Target): boolean {
  return enabled.value && !target.own
}
</script>

<style scoped lang="scss">
.sandbox__switch {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  width: 100%;
  padding: 0.85rem 1rem;
  font: inherit;
  font-weight: 600;
  color: var(--text-primary);
  text-align: left;
  background-color: var(--well-bg);
  border: none;
  border-radius: var(--edge-radius);
  box-shadow: var(--well);
  cursor: pointer;
}

.sandbox__track {
  flex: none;
  width: 56px;
  height: 28px;
  padding: 4px;
  background-color: var(--bg-primary);
  border-radius: var(--edge-radius);
  transition: background-color var(--transition-fast);
}

.sandbox__track--on {
  background-color: var(--accent);
}

.sandbox__knob {
  display: block;
  width: 20px;
  height: 20px;
  background-color: var(--text-primary);
  border-radius: var(--edge-radius);
  transition: transform var(--transition-fast);

  .sandbox__track--on & {
    background-color: var(--accent-text);
    transform: translateX(28px);
  }
}

.sandbox__list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.sandbox__target {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.7rem 1rem;
  background-color: var(--well-bg);
  border-radius: var(--edge-radius);
}

.sandbox__label {
  flex: 1;
}

.sandbox__state {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  font-weight: 600;
  color: var(--text-secondary);
}

.sandbox__target--blocked .sandbox__state {
  color: var(--accent);
}

@media (max-width: 480px) {
  .sandbox__target {
    flex-wrap: wrap;
  }

  .sandbox__state {
    width: 100%;
    padding-left: calc(20px + 0.75rem);
  }
}
</style>
