<template>
  <div class="view">
    <header class="page-header">
      <h1 class="page-header__title">Servers</h1>
      <div class="page-header__actions">
        <button v-if="store.servers.length" class="btn btn--secondary" @click="store.checkAll()"><AppIcon name="refresh" :size="14" />Refresh</button>
        <button class="btn" @click="edit(null)"><AppIcon name="plus" :size="14" />Add server</button>
      </div>
    </header>

    <div v-if="store.servers.length === 0" class="empty empty--centered">
      <p class="empty__title">No servers saved</p>
      <p class="empty__hint">Add a server to see who is online and join it with the right instance.</p>
    </div>
    <div v-else class="rows">
      <div v-for="server in store.servers" :key="server.id" class="row servers__row">
        <img v-if="checkOf(server)?.status?.icon" :src="checkOf(server)?.status?.icon ?? undefined" alt="" class="servers__icon" />
        <span v-else class="servers__icon servers__icon--empty"><AppIcon name="server" :size="22" /></span>
        <span class="row__text">
          <span class="row__title">{{ server.name }}</span>
          <span class="row__meta">{{ checkOf(server)?.status?.motd || server.address }}</span>
        </span>
        <span class="row__aside servers__status">
          <template v-if="checkOf(server)?.status?.online">
            <strong>{{ checkOf(server)?.status?.players }} / {{ checkOf(server)?.status?.max_players }}</strong>
            <span>{{ checkOf(server)?.status?.latency_ms }} ms</span>
          </template>
          <span v-else-if="checkOf(server)?.loading ?? true">Checking</span>
          <span v-else :title="checkOf(server)?.error ?? undefined">Offline</span>
        </span>
        <select
          class="input servers__instance"
          aria-label="Instance used to join"
          :value="chosenInstance(server)?.id ?? ''"
          @change="setInstance(server, ($event.target as HTMLSelectElement).value)"
        >
          <option v-if="!instanceStore.instances.length" value="">No instances</option>
          <option v-for="instance in instanceStore.recent" :key="instance.id" :value="instance.id">{{ instance.name }}</option>
        </select>
        <span class="row__actions">
          <button class="btn btn--small" :disabled="!canJoin(server)" @click="join(server)">Join</button>
          <button class="icon-btn icon-btn--small" aria-label="Edit server" title="Edit" @click="edit(server)"><AppIcon name="edit" :size="14" /></button>
          <button class="icon-btn icon-btn--small" aria-label="Remove server" title="Remove" @click="store.remove(server.id)"><AppIcon name="trash" :size="14" /></button>
        </span>
      </div>
    </div>

    <div v-if="draft" class="modal-overlay" v-backdrop-close="() => (draft = null)">
      <form class="modal modal--narrow" role="dialog" aria-modal="true" aria-labelledby="server-title" @submit.prevent="submit">
        <div class="modal__header">
          <h3 id="server-title" class="modal__title">{{ draft.id ? 'Edit server' : 'Add server' }}</h3>
          <button type="button" class="modal__close" aria-label="Close" @click="draft = null"><AppIcon name="x" :size="18" /></button>
        </div>
        <div class="modal__body">
          <div class="form-group">
            <label class="form-label" for="server-address">Address</label>
            <input id="server-address" ref="addressField" v-model="draft.address" class="input" maxlength="253" placeholder="play.example.net" spellcheck="false" />
            <span v-if="draftError" class="form-error">{{ draftError }}</span>
          </div>
          <div class="form-group">
            <label class="form-label" for="server-name">Name <span class="form-label-optional">(optional)</span></label>
            <input id="server-name" v-model="draft.name" class="input" maxlength="64" />
          </div>
        </div>
        <div class="modal__footer">
          <button type="button" class="btn btn--ghost" @click="draft = null">Cancel</button>
          <button type="submit" class="btn">{{ draft.id ? 'Save server' : 'Add server' }}</button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { vBackdropClose } from '@ui/backdropClose'
import AppIcon from '@/components/AppIcon.vue'
import { useEscapeKey } from '@/composables/useEscapeKey'
import { useInstanceStore } from '@/stores/instances'
import { useLaunchStore } from '@/stores/launch'
import { useNotificationsStore } from '@/stores/notifications'
import { isServerAddress, useServersStore, type SavedServer } from '@/stores/servers'

const REFRESH_MS = 60_000

const store = useServersStore()
const instanceStore = useInstanceStore()
const launchStore = useLaunchStore()
const notifications = useNotificationsStore()

const draft = ref<{ id: string | null; name: string; address: string } | null>(null)
const draftError = ref<string | null>(null)
const addressField = ref<HTMLInputElement | null>(null)
let timer: ReturnType<typeof setInterval> | undefined

const checkOf = (server: SavedServer) => store.checks[server.id]

function chosenInstance(server: SavedServer) {
  return (server.instanceId && instanceStore.byId(server.instanceId)) || instanceStore.recent[0]
}

function setInstance(server: SavedServer, instanceId: string) {
  server.instanceId = instanceId || null
}

function canJoin(server: SavedServer): boolean {
  const instance = chosenInstance(server)
  return !!instance && !launchStore.getState(instance.id).busy && !launchStore.getState(instance.id).running
}

async function join(server: SavedServer) {
  const instance = chosenInstance(server)
  if (!instance) return
  try {
    await launchStore.play(instance.id, server.address)
  } catch (e) {
    notifications.notifyError('Could not start the game', String(e))
  }
}

function edit(server: SavedServer | null) {
  draftError.value = null
  draft.value = server ? { id: server.id, name: server.name, address: server.address } : { id: null, name: '', address: '' }
  nextTick(() => addressField.value?.focus())
}

function submit() {
  if (!draft.value) return
  const address = draft.value.address.trim()
  if (!isServerAddress(address)) {
    draftError.value = 'Enter a host name or IP address, with an optional port such as play.example.net:25565.'
    return
  }
  const existing = store.servers.find((s) => s.id === draft.value?.id)
  store.save({
    id: existing?.id ?? crypto.randomUUID(),
    name: draft.value.name.trim() || address,
    address,
    instanceId: existing?.instanceId ?? null
  })
  draft.value = null
}

useEscapeKey(() => draft.value !== null, () => (draft.value = null))

onMounted(() => {
  for (const instance of instanceStore.instances) launchStore.ensureState(instance.id)
  store.checkAll()
  timer = setInterval(() => document.hidden || store.checkAll(), REFRESH_MS)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped lang="scss">
.view {
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.servers__row {
  padding-block: 0.8rem;
}

.servers__icon {
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: calc(var(--edge-radius) / 2);
  image-rendering: pixelated;
}

.servers__icon--empty {
  display: grid;
  place-items: center;
  color: var(--text-dim);
  background-color: var(--bg-tertiary);
}

.servers__status {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  min-width: 5rem;

  strong {
    color: var(--text-primary);
  }
}

.servers__instance {
  width: 210px;
}

@media (max-width: 900px) {
  .servers__instance {
    width: 130px;
  }
}
</style>
