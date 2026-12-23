<template>
  <aside class="sidebar" :class="{ 'sidebar--compact': compact }">
    <RouterLink to="/" class="sidebar__brand" aria-label="Pretupid Launcher home">
      <img v-if="compact" src="@shared/branding/pretupid_logo_512x.png" alt="" class="sidebar__brand-mark" />
      <img v-else src="@shared/branding/pretupid_logo_full.png" alt="" class="sidebar__brand-logo brand-wordmark" />
    </RouterLink>

    <nav class="sidebar__nav" aria-label="Main">
      <RouterLink
        v-for="item in items"
        :key="item.to"
        :to="item.to"
        class="sidebar__link"
        :class="{ 'sidebar__link--active': isActive(item.to) }"
        :aria-current="isActive(item.to) ? 'page' : undefined"
        :title="compact ? item.label : undefined"
      >
        <AppIcon :name="item.icon" :size="18" />
        <span class="sidebar__link-label">{{ item.label }}</span>
      </RouterLink>
    </nav>

    <button class="sidebar__link" :title="compact ? 'Search (Ctrl+K)' : undefined" @click="$emit('open-palette')">
      <AppIcon name="search" :size="18" />
      <span class="sidebar__link-label">Search</span>
      <kbd class="sidebar__key">Ctrl K</kbd>
    </button>

    <div class="sidebar__spacer" />

    <RouterLink
      v-if="playing"
      :to="{ name: 'instance-detail', params: { id: playing.id } }"
      class="sidebar__now"
    >
      <svg class="sidebar__now-gem" viewBox="0 0 7 8" width="14" height="16" aria-hidden="true" shape-rendering="crispEdges">
        <rect v-for="(px, i) in emeraldPixels" :key="i" :x="px.x" :y="px.y" width="1" height="1" :class="`sidebar__gem-${px.tone}`" />
      </svg>
      <span class="sidebar__now-text">
        <span class="sidebar__now-label">Now playing</span>
        <span class="sidebar__now-name">{{ playing.name }}</span>
      </span>
    </RouterLink>

    <div v-else-if="quickInstance && route.name !== 'home'" class="sidebar__quick">
      <RouterLink :to="{ name: 'instance-detail', params: { id: quickInstance.id } }" class="sidebar__quick-link" :title="quickInstance.name">
        <InstanceIcon :instance="quickInstance" :size="34" />
        <span class="sidebar__quick-text">
          <span class="sidebar__quick-label">Last played</span>
          <span class="sidebar__quick-name">{{ quickInstance.name }}</span>
        </span>
      </RouterLink>
      <PlayButton :instance-id="quickInstance.id" size="small" compact />
    </div>

    <div class="sidebar__footer">
      <div v-if="authStore.authenticated && authStore.profile" class="sidebar__account">
        <img class="sidebar__avatar" :src="`https://mc-heads.net/avatar/${authStore.profile.id}/64`" alt="" loading="lazy" />
        <span class="sidebar__account-name" :title="authStore.profile.name">{{ authStore.profile.name }}</span>
        <button class="sidebar__icon-btn" title="Sign out" aria-label="Sign out" @click="handleLogout">
          <AppIcon name="logout" :size="16" />
        </button>
      </div>
      <button v-else class="btn btn--small btn--block" :disabled="authStore.loading" @click="handleLogin">
        <AppIcon name="login" :size="14" />
        {{ authStore.loading ? 'Signing in' : 'Sign in' }}
      </button>

      <div class="sidebar__tools">
        <button class="sidebar__icon-btn sidebar__settings" title="Settings" @click.stop="$emit('open-settings')">
          <AppIcon name="settings" :size="17" />
          <span>Settings</span>
        </button>
        <NotificationChevron />
      </div>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppIcon, { type IconName } from '@/components/AppIcon.vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import NotificationChevron from '@/components/NotificationChevron.vue'
import PlayButton from '@/components/PlayButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationsStore } from '@/stores/notifications'
import { useLaunchStore } from '@/stores/launch'
import { useInstanceStore } from '@/stores/instances'
import { useSettingsStore } from '@/stores/settings'

defineEmits<{ (e: 'open-settings'): void; (e: 'open-palette'): void }>()

const authStore = useAuthStore()
const notifications = useNotificationsStore()
const launchStore = useLaunchStore()
const instanceStore = useInstanceStore()
const route = useRoute()
const settingsStore = useSettingsStore()
const compact = computed(() => settingsStore.settings.sidebarCompact)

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

const playing = computed(() => {
  for (const [id, state] of Object.entries(launchStore.states)) {
    if (state.running) {
      return { id, name: instanceStore.byId(id)?.name ?? 'Minecraft' }
    }
  }
  return null
})

const EMERALD = [
  '..ddd..',
  '.dmlmd.',
  'dmlwlmd',
  'dmmlmmd',
  'dmmmmsd',
  '.dmmsd.',
  '..dsd..',
  '...d...'
]
const TONES: Record<string, string> = { d: 'dark', m: 'mid', l: 'light', w: 'glint', s: 'shade' }
const emeraldPixels = EMERALD.flatMap((row, y) =>
  [...row].flatMap((c, x) => (TONES[c] ? [{ x, y, tone: TONES[c] }] : []))
)

const quickInstance = computed(() => {
  if (!authStore.authenticated) return null
  return instanceStore.recent.find((i) => i.last_played) ?? null
})

async function handleLogin() {
  try {
    await authStore.login()
  } catch (e) {
    notifications.notifyError('Sign-in failed', String(e))
  }
}

async function handleLogout() {
  await authStore.logout()
  await authStore.check()
  notifications.notifyInfo('Signed out', 'Your Microsoft account has been disconnected.')
}
</script>

<style scoped lang="scss">
.sidebar {
  width: var(--sidebar-width);
  height: 100vh;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  padding: 1rem 0.75rem 0.85rem;
  overflow-y: auto;
  overflow-x: hidden;
  background-color: var(--bg-secondary);
  border-right: 1px solid var(--border-color);
}

.sidebar__brand {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  padding: 0.25rem 0.5rem 1rem;
  color: var(--text-primary);
  text-decoration: none;
}

.sidebar__brand-logo {
  display: block;
  width: 100%;
  max-width: 190px;
  height: auto;
}

.sidebar__nav {
  display: flex;
  flex-direction: column;
  gap: 0.2rem;
}

.sidebar__link {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.6rem 0.75rem;
  color: var(--text-secondary);
  text-decoration: none;
  border-radius: var(--edge-radius);
  transition: background-color var(--transition-fast), color var(--transition-fast);

  &:hover {
    color: var(--text-primary);
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: -2px;
  }
}

.sidebar__link--active {
  color: var(--text-primary);
  font-weight: 600;
  background-color: var(--surface-hover);

  .app-icon {
    color: var(--accent);
  }
}

.sidebar__link-label {
  font-family: var(--font-ui);
  font-size: 0.94rem;
}

.sidebar__key {
  margin-left: auto;
  font-family: inherit;
  font-size: 0.75rem;
  color: var(--text-dim);
}

.sidebar__spacer {
  flex: 1;
  min-height: 1rem;
}

.sidebar__now,
.sidebar__quick {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  margin-bottom: 0.5rem;
  padding: 0.55rem;
  background-color: var(--bg-tertiary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
}

.sidebar__now {
  color: inherit;
  text-decoration: none;
  transition: border-color var(--transition-fast);

  &:hover {
    border-color: var(--accent);
  }
}

.sidebar__now-gem {
  flex-shrink: 0;
  margin: 0 0.15rem 0 0.25rem;
  image-rendering: pixelated;
  filter: drop-shadow(1px 1px 0 rgb(0 0 0 / 0.45));
}

.sidebar__gem-dark {
  fill: #0a5c2b;
}

.sidebar__gem-mid {
  fill: #17b04f;
}

.sidebar__gem-shade {
  fill: #11893d;
}

.sidebar__gem-light {
  fill: #5ee38a;
}

.sidebar__gem-glint {
  fill: #e6ffee;
}

.sidebar__now-text,
.sidebar__quick-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.sidebar__now-label,
.sidebar__quick-label {
  font-size: 0.72rem;
  color: var(--text-dim);
}

.sidebar__now-label {
  font-family: var(--font-ui);
  font-size: 0.68rem;
  text-transform: none;
  color: var(--text-secondary);
}

.sidebar__now-name,
.sidebar__quick-name {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: 0.88rem;
  font-weight: 600;
  color: var(--text-primary);
}

.sidebar__quick-link {
  display: flex;
  flex: 1;
  align-items: center;
  gap: 0.6rem;
  min-width: 0;
  color: inherit;
  text-decoration: none;

  &:hover .sidebar__quick-name {
    color: var(--accent);
  }
}

.sidebar__footer {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  padding-top: 0.6rem;
  border-top: 1px solid var(--border-color);
}

.sidebar__account {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.3rem 0.25rem 0.3rem 0.4rem;
}

.sidebar__avatar {
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  border-radius: var(--edge-radius);
  image-rendering: pixelated;
}

.sidebar__account-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: 0.9rem;
  font-weight: 600;
}

.sidebar__tools {
  display: flex;
  align-items: center;
  gap: 0.25rem;
}

.sidebar__icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.6rem;
  min-width: 36px;
  height: 36px;
  padding: 0 0.5rem;
  font-size: 0.9rem;
  color: var(--text-secondary);
  background: none;
  border: none;
  border-radius: var(--edge-radius);
  cursor: pointer;
  transition: background-color var(--transition-fast), color var(--transition-fast);

  &:hover {
    color: var(--text-primary);
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: -2px;
  }
}

.sidebar__settings {
  flex: 1;
  justify-content: flex-start;
}

.sidebar--compact {
  width: 64px;

  .sidebar__brand {
    justify-content: center;
    padding: 0.1rem 0 0.9rem;
  }

  .sidebar__link,
  .sidebar__now {
    justify-content: center;
    padding-left: 0;
    padding-right: 0;
  }

  .sidebar__link-label,
  .sidebar__key,
  .sidebar__now-text,
  .sidebar__quick-link,
  .sidebar__account-name,
  .sidebar__settings span {
    display: none;
  }

  .sidebar__now-gem {
    margin: 0;
  }

  .sidebar__quick {
    justify-content: center;
    padding: 0;
    background: none;
    border: none;
  }

  .sidebar__account,
  .sidebar__tools {
    flex-direction: column;
    padding: 0;
  }

  .sidebar__settings {
    flex: none;
    justify-content: center;
  }
}

.sidebar__brand-mark {
  width: 34px;
  height: 34px;
  image-rendering: pixelated;
}
</style>
