<template>
  <article
    class="instance-card"
    :class="{ 'instance-card--row': row, 'instance-card--running': state.running, 'instance-card--installing': installing }"
    tabindex="0"
    @click="open"
    @keydown.enter="open"
  >
    <BlockWall v-if="!row" :instance="instance" class="instance-card__wall" />
    <div class="instance-card__top">
      <InstanceIcon :instance="instance" :size="row ? 36 : 56" />
      <div class="instance-card__heading">
        <h3 class="instance-card__name" :title="instance.name">{{ instance.name }}</h3>
        <span class="instance-card__version">{{ loaderLabel(instance.mod_loader) }} {{ instance.minecraft_version }}</span>
      </div>
      <DropdownMenu @keydown.enter.stop>
        <template #trigger="{ toggle, open: menuOpen }">
          <button
            class="icon-btn icon-btn--small"
            aria-label="More actions"
            aria-haspopup="menu"
            :aria-expanded="menuOpen"
            @click="toggle"
          >
            <AppIcon name="more" :size="16" />
          </button>
        </template>
        <template #default="{ close }">
          <button class="menu__item" role="menuitem" @click="run(close, open)"><AppIcon name="sliders" :size="14" />Manage</button>
          <button class="menu__item" role="menuitem" @click="run(close, openFolder)"><AppIcon name="folder" :size="14" />Open folder</button>
          <button class="menu__item" role="menuitem" :disabled="busy" @click="run(close, duplicate)"><AppIcon name="copy" :size="14" />Duplicate</button>
          <button class="menu__item" role="menuitem" @click="run(close, toggleHotbar)">
            <AppIcon name="pin" :size="14" />{{ hotbar.has(instance.id) ? 'Remove from hotbar' : 'Add to hotbar' }}
          </button>
          <div class="menu__divider" />
          <button class="menu__item menu__item--danger" role="menuitem" :disabled="busy" @click="run(close, () => emit('delete', instance))">
            <AppIcon name="trash" :size="14" />Delete
          </button>
        </template>
      </DropdownMenu>
    </div>

    <p v-if="installing" class="instance-card__status">
      {{ installState?.message || 'Installing modpack' }}
    </p>
    <p v-else-if="state.running" class="instance-card__status instance-card__status--running">
      Running
    </p>
    <div class="instance-card__footer">
      <span @click.stop>
        <PlayButton :instance-id="instance.id" size="small" />
      </span>
      <span v-if="!installing && !state.running" class="instance-card__meta">
        {{ instance.last_played ? formatRelative(instance.last_played) : 'New' }}<template v-if="instance.playtime_seconds > 0">, {{ formatPlaytime(instance.playtime_seconds) }}</template>
      </span>
    </div>
  </article>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import BlockWall from '@/components/BlockWall.vue'
import DropdownMenu from '@/components/DropdownMenu.vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import PlayButton from '@/components/PlayButton.vue'
import { useHotbarStore } from '@/stores/hotbar'
import { useLaunchStore } from '@/stores/launch'
import { useInstallsStore } from '@/stores/installs'
import { useInstanceStore } from '@/stores/instances'
import { useNotificationsStore } from '@/stores/notifications'
import { openInstanceFolder } from '@/api'
import { formatPlaytime, formatRelative, loaderLabel } from '@/utils/format'
import type { Instance } from '@/types'

const props = defineProps<{ instance: Instance; row?: boolean }>()
const emit = defineEmits<{ (e: 'delete', instance: Instance): void }>()

const router = useRouter()
const launchStore = useLaunchStore()
const hotbar = useHotbarStore()
const installs = useInstallsStore()
const instanceStore = useInstanceStore()
const notifications = useNotificationsStore()

const state = computed(() => launchStore.getState(props.instance.id))
const installState = computed(() => installs.getState(props.instance.id))
const installing = computed(() => installs.isInstalling(props.instance.id))
const busy = computed(() => state.value.busy || installing.value)

function open() {
  router.push({ name: 'instance-detail', params: { id: props.instance.id } })
}

function run(close: () => void, action: () => unknown) {
  close()
  action()
}

function toggleHotbar() {
  if (hotbar.has(props.instance.id)) hotbar.remove(props.instance.id)
  else hotbar.add(props.instance.id)
}

async function openFolder() {
  try {
    await openInstanceFolder(props.instance.id)
  } catch (e) {
    notifications.notifyError('Could not open folder', String(e))
  }
}

async function duplicate() {
  try {
    const copy = await instanceStore.duplicate(props.instance.id)
    notifications.notifySuccess('Instance duplicated', `${copy.name} was created with the same mods and settings.`)
  } catch (e) {
    notifications.notifyError('Duplicate failed', String(e))
  }
}
</script>

<style scoped lang="scss">
.instance-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 0.8rem;
  padding: 0 1rem 1rem;
  overflow: hidden;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: var(--ledge);
  cursor: pointer;

  &:hover {
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 3px solid var(--accent);
    outline-offset: 2px;
  }
}

.instance-card__wall {
  height: 84px;
  margin: 0 -1rem -2.6rem;
}

.instance-card__top {
  position: relative;
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: end;
  gap: 0.6rem 0.5rem;

  > :first-child {
    box-shadow: 0 0 0 4px var(--bg-secondary);
  }

  > .instance-card__heading {
    grid-row: 2;
    grid-column: 1 / -1;
  }
}

.instance-card:hover .instance-card__top > :first-child {
  box-shadow: 0 0 0 4px var(--bg-tertiary);
}

.instance-card__heading {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 0.15rem;
  min-width: 0;
}

.instance-card__name {
  display: -webkit-box;
  margin: 0;
  overflow: hidden;
  font-size: 1.02rem;
  line-height: 1.3;
  overflow-wrap: anywhere;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.instance-card__version {
  font-size: 0.86rem;
  color: var(--text-secondary);
}

.instance-card__meta,
.instance-card__status {
  min-width: 0;
  margin: 0;
  overflow: hidden;
  font-size: 0.82rem;
  color: var(--text-dim);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.instance-card__status {
  color: var(--accent);
}

.instance-card__status--running {
  font-weight: 700;
  color: var(--success);
}

.instance-card__footer {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 0.4rem 0.75rem;
  margin-top: auto;

  .instance-card__meta {
    flex: 1 1 4.8rem;
    text-align: right;
  }
}

.instance-card--running {
  box-shadow: inset 0 -4px 0 var(--success);
}

.instance-card--row {
  flex-direction: row;
  align-items: center;
  gap: 0.9rem;
  padding: 0.6rem 0.9rem;
  border-radius: 0;
  box-shadow: none;

  &:focus-visible {
    outline-offset: -3px;
  }

  .instance-card__top {
    display: contents;

    > :first-child {
      box-shadow: none;
    }

    > :last-child {
      order: 3;
    }
  }

  .instance-card__status {
    order: 1;
  }

  .instance-card__name {
    font-size: 0.94rem;
    -webkit-line-clamp: 1;
  }

  .instance-card__footer {
    flex-flow: row-reverse nowrap;
    order: 2;
    margin: 0;
  }
}
</style>
