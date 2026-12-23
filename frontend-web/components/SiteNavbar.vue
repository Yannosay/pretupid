<template>
  <header class="navbar" :class="{ 'navbar--clear': clear }">
    <NuxtLink to="/" class="navbar__brand">
      <img :src="wordmark" alt="Pretupid" width="210" height="19" class="navbar__wordmark brand-wordmark" />
      <img :src="icon" alt="Pretupid" width="34" height="34" class="navbar__icon" />
    </NuxtLink>

    <nav class="navbar__nav" aria-label="Primary">
      <NuxtLink to="/" class="navbar__link">Home</NuxtLink>
      <NuxtLink to="/features" class="navbar__link">Features</NuxtLink>
      <NuxtLink to="/security" class="navbar__link">Security</NuxtLink>
      <NuxtLink to="/news" class="navbar__link">News</NuxtLink>
      <NuxtLink to="/download" class="navbar__link">Download</NuxtLink>
      <NuxtLink to="/about" class="navbar__link">About</NuxtLink>
    </nav>

    <div class="navbar__actions">
      <button
        type="button"
        class="btn btn--secondary btn--small navbar__open"
        @click="openLauncher"
      >
        Open Launcher
      </button>
      <button
        type="button"
        class="navbar__settings"
        aria-label="Open appearance settings"
        @click="$emit('open-settings')"
      >
        <SiteIcon name="sliders" :size="18" />
      </button>
    </div>
  </header>
</template>

<script setup lang="ts">
import wordmark from '@shared/branding/pretupid_logo_full.png'
import icon from '@shared/branding/pretupid_logo_512x.png'
import { useLauncherBridge } from '~/composables/useLauncherBridge'

defineProps<{ clear?: boolean }>()

defineEmits<{
  (e: 'open-settings'): void
}>()

const { openLauncher } = useLauncherBridge()
</script>

<style scoped lang="scss">
.navbar {
  position: sticky;
  top: 0;
  z-index: 500;
  display: flex;
  align-items: stretch;
  gap: 1.75rem;
  min-height: var(--navbar-height);
  padding: 0 1.5rem;
  background-color: var(--bg-secondary);
  box-shadow: 0 3px 0 var(--ledge-color);
  transition: background-color var(--transition-normal), box-shadow var(--transition-normal);
}

@media (min-width: 801px) {
  .navbar--clear {
    background-color: transparent;
    box-shadow: none;

    .navbar__link {
      color: #f6f4ff;

      &:hover {
        background-color: rgba(20, 15, 38, 0.45);
      }
    }

    .navbar__wordmark {
      filter: none;
    }

    .navbar__link.router-link-active {
      color: #f6f4ff;
      background-color: transparent;
    }
  }
}

.navbar__brand {
  display: flex;
  flex: none;
  align-items: center;
}

.navbar__wordmark {
  display: block;
  width: 210px;
  height: auto;
}

.navbar__icon {
  display: none;
  width: 34px;
  height: 34px;
}

.navbar__nav {
  display: flex;
  flex: 1;
}

.navbar__link {
  display: flex;
  align-items: center;
  padding: 3px 1rem 0;
  font-weight: 600;
  color: var(--text-secondary);
  text-decoration: none;
  border-bottom: 3px solid transparent;

  &:hover {
    color: var(--text-primary);
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: -3px;
  }
}

.navbar__link.router-link-active {
  color: var(--text-primary);
  background-color: var(--bg-primary);
  border-bottom-color: var(--accent);
}

.navbar__actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.navbar__settings {
  display: inline-grid;
  place-items: center;
  width: 38px;
  height: 36px;
  padding: 0 0 3px;
  color: var(--text-primary);
  background-color: var(--bg-tertiary);
  border: none;
  border-radius: var(--edge-radius);
  box-shadow: var(--slab);
  cursor: pointer;

  &:hover {
    background-color: var(--surface-hover);
  }

  &:active {
    padding: 3px 0 0;
    box-shadow: var(--slab-pressed);
  }

  &:focus-visible {
    outline: 2px solid var(--text-primary);
    outline-offset: 2px;
  }
}

@media (max-width: 1020px) {
  .navbar__wordmark {
    display: none;
  }

  .navbar__icon {
    display: block;
  }
}

@media (max-width: 800px) {
  .navbar {
    flex-wrap: wrap;
    gap: 0 1rem;
    padding: 0.6rem 0 0;
  }

  .navbar__brand {
    padding-left: 1rem;
  }

  .navbar__actions {
    margin-left: auto;
    padding-right: 1rem;
  }

  .navbar__nav {
    order: 3;
    flex-basis: 100%;
    margin-top: 0.5rem;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .navbar__link {
    flex: 1 0 auto;
    justify-content: center;
    padding: 0.4rem 0.5rem;
    font-size: 0.9rem;
  }
}
</style>
