<template>
  <button
    type="button"
    role="switch"
    class="client-offer"
    :class="{ 'client-offer--on': modelValue }"
    :aria-checked="modelValue"
    :disabled="disabled"
    @click="toggle"
  >
    <span class="client-offer__logo">
      <img :src="logo" alt="" />
    </span>
    <span class="client-offer__text">
      <span class="client-offer__title">
        Install Pretupid Client
        <span class="client-offer__tag">Recommended</span>
      </span>
      <span class="client-offer__hint">Mod menu, HUD, FPS boost, zoom, cosmetics and the Pretupid badge. You can remove it any time.</span>
    </span>
    <span class="client-offer__switch" aria-hidden="true" />
  </button>
</template>

<script setup lang="ts">
import logo from '@shared/branding/pretupid_logo_512x.png'

const props = defineProps<{ modelValue: boolean; disabled?: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void }>()

function toggle() {
  emit('update:modelValue', !props.modelValue)
}
</script>

<style scoped lang="scss">
.client-offer {
  display: flex;
  align-items: center;
  gap: 0.9rem;
  width: 100%;
  padding: 0.85rem 1rem;
  text-align: left;
  font: inherit;
  color: var(--text-primary);
  background-color: var(--bg-tertiary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  cursor: pointer;
  transition: border-color var(--transition-fast);

  &:hover:not(:disabled) {
    border-color: var(--border-strong);
  }

  &:focus-visible {
    outline: 2px solid var(--text-primary);
    outline-offset: 2px;
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.client-offer__logo {
  display: inline-flex;
  flex-shrink: 0;
  width: 44px;
  height: 44px;

  img {
    width: 100%;
    height: 100%;
    image-rendering: pixelated;
  }
}

.client-offer__text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 0.25rem;
  min-width: 0;
}

.client-offer__title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
  font-family: var(--font-ui);
  font-size: 0.92rem;
}

.client-offer__tag {
  padding: 0.1rem 0.35rem;
  font-size: 0.58rem;
  color: var(--accent);
  border: 1px solid color-mix(in srgb, var(--accent) 55%, transparent);
  border-radius: var(--edge-radius);
}

.client-offer__hint {
  font-size: 0.85rem;
  line-height: 1.35;
  color: var(--text-secondary);
}

.client-offer__switch {
  position: relative;
  flex-shrink: 0;
  width: 42px;
  height: 24px;
  background-color: var(--bg-tertiary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  transition: background-color var(--transition-fast), border-color var(--transition-fast);

  &::after {
    content: '';
    position: absolute;
    top: 2px;
    left: 2px;
    width: 18px;
    height: 18px;
    background-color: var(--text-secondary);
    border-radius: var(--edge-radius);
    transition: background-color var(--transition-fast);
  }
}

.client-offer--on {
  border-color: var(--accent);

  &:hover:not(:disabled) {
    border-color: var(--accent);
  }

  .client-offer__tag {
    color: var(--accent-text);
    background-color: var(--accent);
    border-color: var(--accent);
  }

  .client-offer__switch {
    background-color: var(--accent);
    border-color: var(--accent);

    &::after {
      transform: translateX(18px);
      background-color: var(--accent-text);
    }
  }
}
</style>
