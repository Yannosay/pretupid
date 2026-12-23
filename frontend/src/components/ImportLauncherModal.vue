<template>
  <div class="modal-overlay" v-backdrop-close="close">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="import-launcher-title">
      <div class="modal__header">
        <h3 id="import-launcher-title" class="modal__title">Import from another launcher</h3>
        <button class="modal__close" aria-label="Close" @click="close"><AppIcon name="x" :size="18" /></button>
      </div>
      <div class="modal__body">
        <div v-if="loading" class="pixel-loader">
          Looking for instances
          <span class="pixel-loader__dots"><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /></span>
        </div>
        <div v-else-if="error" class="form-error form-error--block">{{ error }}</div>
        <div v-else-if="found.length === 0" class="empty">
          <p class="empty__title">No instances found</p>
          <p class="empty__hint">Pretupid looks for Prism Launcher, MultiMC, PolyMC, Modrinth App and CurseForge.</p>
        </div>
        <template v-else>
          <section v-for="launcher in launchers" :key="launcher" class="import">
            <h4 class="import__launcher">{{ launcher }}</h4>
            <div class="rows">
              <label v-for="item in found.filter((i) => i.launcher === launcher)" :key="item.key" class="row row--link">
                <input v-model="chosen" type="checkbox" class="checkbox" :value="item.key" :disabled="busy" />
                <span class="row__text">
                  <span class="row__title">{{ item.name }}</span>
                  <span class="row__meta">{{ loaderLabel(item.mod_loader) }} {{ item.minecraft_version }}</span>
                </span>
              </label>
            </div>
          </section>
        </template>
      </div>
      <div class="modal__footer">
        <button class="btn btn--ghost" :disabled="busy" @click="close">Cancel</button>
        <button class="btn" :disabled="busy || chosen.length === 0" @click="importChosen">
          {{ busy ? `Importing ${done + 1} of ${chosen.length}` : chosen.length > 1 ? `Import ${chosen.length} instances` : 'Import instance' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { vBackdropClose } from '@ui/backdropClose'
import AppIcon from '@/components/AppIcon.vue'
import { importForeignInstance, listForeignInstances } from '@/api'
import { useEscapeKey } from '@/composables/useEscapeKey'
import { useInstanceStore } from '@/stores/instances'
import { useNotificationsStore } from '@/stores/notifications'
import type { ForeignInstance } from '@/types'
import { loaderLabel } from '@/utils/format'

const emit = defineEmits<{ (e: 'close'): void }>()

const instanceStore = useInstanceStore()
const notifications = useNotificationsStore()

const loading = ref(true)
const error = ref<string | null>(null)
const found = ref<ForeignInstance[]>([])
const chosen = ref<string[]>([])
const busy = ref(false)
const done = ref(0)

const launchers = computed(() => [...new Set(found.value.map((i) => i.launcher))])

function close() {
  if (!busy.value) emit('close')
}

async function importChosen() {
  busy.value = true
  done.value = 0
  const failed: string[] = []
  for (const key of chosen.value) {
    try {
      await importForeignInstance(key)
    } catch (e) {
      failed.push(`${found.value.find((i) => i.key === key)?.name ?? key}: ${String(e)}`)
    }
    done.value++
  }
  const imported = chosen.value.length - failed.length
  busy.value = false
  await instanceStore.load(true)
  if (imported > 0) notifications.notifySuccess('Import finished', `${imported} ${imported === 1 ? 'instance was' : 'instances were'} added to your library.`)
  if (failed.length) notifications.notifyError('Some instances were not imported', failed.join('\n'))
  emit('close')
}

onMounted(async () => {
  try {
    found.value = await listForeignInstances()
  } catch (e) {
    error.value = String(e)
  } finally {
    loading.value = false
  }
})

useEscapeKey(() => true, close)
</script>

<style scoped>
.import {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.import__launcher {
  font-family: var(--font-ui);
  font-size: 0.92rem;
}
</style>
