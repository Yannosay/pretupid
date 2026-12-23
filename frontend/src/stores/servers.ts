import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { pingServer } from '@/api'
import type { ServerStatus } from '@/types'

export interface SavedServer {
  id: string
  name: string
  address: string
  instanceId: string | null
}

export interface ServerCheck {
  loading: boolean
  status: ServerStatus | null
  error: string | null
}

const STORAGE_KEY = 'pretupid.servers'
const ADDRESS = /^(\[[0-9a-f:]+\]|[a-z0-9._-]+)(:\d{1,5})?$/i

function read(): SavedServer[] {
  try {
    const stored: unknown = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]')
    if (!Array.isArray(stored)) return []
    return stored
      .filter((entry) => entry && typeof entry.id === 'string' && typeof entry.address === 'string' && isServerAddress(entry.address))
      .map((entry) => ({
        id: entry.id,
        address: entry.address,
        name: typeof entry.name === 'string' && entry.name ? entry.name : entry.address,
        instanceId: typeof entry.instanceId === 'string' ? entry.instanceId : null
      }))
  } catch {
    return []
  }
}

export function isServerAddress(address: string): boolean {
  if (address.length > 253 || !ADDRESS.test(address)) return false
  const port = /:(\d{1,5})$/.exec(address.replace(/^\[.*\]/, ''))?.[1]
  return port === undefined || (Number(port) > 0 && Number(port) <= 65535)
}

export const useServersStore = defineStore('servers', () => {
  const servers = ref<SavedServer[]>(read())
  const checks = ref<Record<string, ServerCheck>>({})

  watch(servers, (value) => localStorage.setItem(STORAGE_KEY, JSON.stringify(value)), { deep: true })

  async function check(server: SavedServer) {
    if (checks.value[server.id]?.loading) return
    checks.value[server.id] = { loading: true, status: checks.value[server.id]?.status ?? null, error: null }
    let next: ServerCheck
    try {
      next = { loading: false, status: await pingServer(server.address), error: null }
    } catch (e) {
      next = { loading: false, status: null, error: String(e) }
    }
    if (servers.value.some((s) => s.id === server.id)) checks.value[server.id] = next
  }

  function checkAll() {
    return Promise.all(servers.value.map(check))
  }

  function save(server: SavedServer) {
    const index = servers.value.findIndex((s) => s.id === server.id)
    if (index >= 0) servers.value[index] = server
    else servers.value.push(server)
    delete checks.value[server.id]
    return check(server)
  }

  function remove(id: string) {
    servers.value = servers.value.filter((s) => s.id !== id)
    delete checks.value[id]
  }

  return { servers, checks, check, checkAll, save, remove }
})
