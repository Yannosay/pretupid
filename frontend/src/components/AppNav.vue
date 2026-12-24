<template>
  <header class="nav" :class="side ? 'nav--side' : 'nav--top'">
    <RouterLink to="/" class="nav__brand" aria-label="Pretupid Launcher home">
      <img v-if="side" src="@shared/branding/pretupid_logo_512x.png" alt="" class="nav__mark" />
      <img v-else src="@shared/branding/pretupid_logo_full.png" alt="" class="nav__logo brand-wordmark" />
    </RouterLink>

    <nav class="nav__links" aria-label="Main">
      <RouterLink
        v-for="item in items"
        :key="item.to"
        :to="item.to"
        class="nav__link"
        :class="{ 'nav__link--active': isActive(item.to) }"
        :aria-label="item.label"
        :aria-current="isActive(item.to) ? 'page' : undefined"
      >
        <AppIcon :name="item.icon" :size="side ? 20 : 17" />
        <span class="nav__label">{{ item.label }}</span>
      </RouterLink>
    </nav>

    <div class="nav__tools">
      <button class="nav__tool" title="Search (Ctrl+K)" aria-label="Search" @click="$emit('open-palette')">
        <AppIcon name="search" :size="18" />
      </button>
      <NotificationChevron />
      <button class="nav__tool" title="Settings (Ctrl+,)" aria-label="Settings" @click.stop="$emit('open-settings')">
        <AppIcon name="settings" :size="18" />
      </button>
      <DropdownMenu v-if="authStore.authenticated && authStore.profile">
        <template #trigger="{ toggle, open: menuOpen }">
          <button class="nav__account" :title="authStore.profile.name" aria-label="Account" aria-haspopup="menu" :aria-expanded="menuOpen" @click="toggle">
            <img :src="`https://mc-heads.net/avatar/${authStore.profile.id}/64`" alt="" />
          </button>
        </template>
        <template #default="{ close }">
          <span class="nav__account-name">{{ authStore.profile.name }}</span>
          <button class="menu__item" role="menuitem" @click="run(close, () => router.push('/profile'))"><AppIcon name="user" :size="14" />Skins</button>
          <button class="menu__item" role="menuitem" @click="run(close, logout)"><AppIcon name="logout" :size="14" />Sign out</button>
        </template>
      </DropdownMenu>
      <button v-else class="btn btn--small" :disabled="authStore.loading" @click="login">
        {{ authStore.loading ? 'Signing in' : 'Sign in' }}
      </button>
    </div>
  </header>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppIcon, { type IconName } from '@/components/AppIcon.vue'
import DropdownMenu from '@/components/DropdownMenu.vue'
import NotificationChevron from '@/components/NotificationChevron.vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationsStore } from '@/stores/notifications'
import { useSettingsStore } from '@/stores/settings'

defineEmits<{ (e: 'open-settings'): void; (e: 'open-palette'): void }>()

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const notifications = useNotificationsStore()
const settingsStore = useSettingsStore()
const side = computed(() => settingsStore.settings.navigation === 'side')

const items: { to: string; label: string; icon: IconName }[] = [
  { to: '/', label: 'Home', icon: 'home' },
  { to: '/library', label: 'Library', icon: 'library' },
  { to: '/browse', label: 'Browse', icon: 'compass' },
  { to: '/servers', label: 'Servers', icon: 'server' },
  { to: '/screenshots', label: 'Screenshots', icon: 'image' },
  { to: '/profile', label: 'Skins', icon: 'user' }
]

function isActive(path: string): boolean {
  if (path === '/') return route.path === '/'
  if (path === '/library') return route.path.startsWith('/library') || route.path.startsWith('/instance')
  return route.path.startsWith(path)
}

function run(close: () => void, action: () => unknown) {
  close()
  void action()
}

async function login() {
  try {
    await authStore.login()
  } catch (e) {
    notifications.notifyError('Sign-in failed', String(e))
  }
}

async function logout() {
  await authStore.logout()
  await authStore.check()
  notifications.notifyInfo('Signed out', 'Your Microsoft account has been disconnected.')
}
</script>

<style scoped lang="scss">
.nav {
  position: relative;
  z-index: 30;
  display: flex;
  background-color: var(--bg-secondary);
}

.nav__link,
.nav__tool {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--text-secondary);

  &:hover {
    color: var(--text-primary);
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: -2px;
  }
}

.nav__tool {
  width: 38px;
  height: 38px;
  border-radius: var(--edge-radius);
}

.nav__tools {
  display: flex;
  align-items: center;
  gap: 0.2rem;
}

.nav__account {
  width: 34px;
  height: 34px;
  margin-left: 0.4rem;
  overflow: hidden;
  border-radius: var(--edge-radius);

  img {
    width: 100%;
    height: 100%;
    image-rendering: pixelated;
  }

  &:hover,
  &[aria-expanded='true'] {
    box-shadow: 0 0 0 2px var(--text-primary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
  }
}

.nav__account-name {
  padding: 0.45rem 0.7rem;
  font-weight: 700;
}

.nav--top {
  align-items: stretch;
  gap: 1.5rem;
  height: 58px;
  padding: 0 1.25rem;
  box-shadow: inset 0 -2px 0 var(--border-color);

  .nav__brand {
    display: flex;
    align-items: center;
    width: 158px;
  }

  .nav__logo {
    width: 100%;
    height: auto;
  }

  .nav__links {
    display: flex;
    flex: 1;
    min-width: 0;
    container: nav-links / inline-size;
  }

  .nav__link {
    gap: 0.5rem;
    padding: 0 0.95rem;
    font-size: 0.92rem;
    font-weight: 500;
  }

  .nav__link--active {
    font-weight: 700;
    color: var(--accent-text);
    background-color: var(--accent);
    box-shadow: var(--slab);

    &:hover {
      color: var(--accent-text);
      background-color: var(--accent);
    }
  }
}

.nav--side {
  flex-direction: column;
  align-items: stretch;
  gap: 0.75rem;
  width: 5.5rem;
  padding: 0.85rem 0 0.75rem;
  overflow: hidden auto;
  box-shadow: inset -2px 0 0 var(--border-color);

  .nav__brand {
    display: flex;
    justify-content: center;
  }

  .nav__mark {
    width: 44px;
    height: 44px;
    image-rendering: pixelated;
  }

  .nav__links {
    display: flex;
    flex: 1;
    flex-direction: column;
  }

  .nav__link {
    flex-direction: column;
    gap: 0.25rem;
    padding: 0.6rem 0;
    font-size: 0.74rem;
    font-weight: 500;
  }

  .nav__link--active {
    font-weight: 700;
    color: var(--accent-text);
    background-color: var(--accent);
    box-shadow: var(--slab);

    &:hover {
      color: var(--accent-text);
      background-color: var(--accent);
    }
  }

  .nav__tools {
    flex-direction: column;
  }

  .nav__account {
    margin: 0.35rem 0 0;
  }
}

@media (max-height: 42rem) {
  .nav--side {
    gap: 0.4rem;
    padding: 0.5rem 0;

    .nav__mark {
      width: 34px;
      height: 34px;
    }

    .nav__link {
      gap: 0.15rem;
      padding: 0.4rem 0;
    }

    .nav__tool {
      height: 32px;
    }
  }
}

@media (max-width: 1080px) {
  .nav--top {
    gap: 0.9rem;
  }
}

@media (max-width: 820px) {
  .nav--top {
    .nav__brand {
      display: none;
    }
  }
}

@container nav-links (max-width: 41.5rem) {
  .nav--top .nav__link {
    padding: 0 0.75rem;

    .app-icon {
      display: none;
    }
  }
}

@container nav-links (max-width: 30rem) {
  .nav--top .nav__link {
    padding: 0 1.1rem;

    .app-icon {
      display: block;
    }
  }

  .nav--top .nav__label {
    display: none;
  }
}
</style>
