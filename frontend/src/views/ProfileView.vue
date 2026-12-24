<template>
  <div class="profile-view">
    <header class="page-header">
      <h1 class="page-header__title">Skins</h1>
      <button v-if="authStore.authenticated" class="btn btn--ghost btn--small" :disabled="profileStore.loading" @click="loadProfileData">
        <AppIcon name="refresh" :size="14" />
        Refresh
      </button>
    </header>

    <div v-if="!authStore.authenticated" class="profile-view__auth">
      <p class="text-secondary">Sign in with your Microsoft account to manage skins and capes.</p>
      <button class="btn" :disabled="authStore.loading" @click="authStore.login">
        {{ authStore.loading ? 'Signing in...' : 'Sign in with Microsoft' }}
      </button>
    </div>

    <template v-else>
      <div v-if="profileStore.error && !importModalOpen" class="profile-view__notice">{{ profileStore.error }}</div>

      <div class="profile-view__grid">
        <section class="stage" aria-label="Preview">
          <div class="stage__view">
            <SkinPreview3D
              ref="preview"
              :skin-url="previewSkinUrl"
              :cape-url="profileStore.activeCape?.data_url ?? null"
              :model="activeSlot?.model_type ?? null"
              :animation="animation"
              :facing="facing"
            />
            <div class="stage__camera">
              <button class="icon-btn" title="Turn around" aria-label="Turn around" @click="facing = facing === 'front' ? 'back' : 'front'">
                <AppIcon name="turn" :size="16" />
              </button>
              <button class="icon-btn" title="Reset view" aria-label="Reset view" @click="resetView">
                <AppIcon name="history" :size="16" />
              </button>
            </div>
          </div>

          <div class="stage__panel">
            <div class="stage__identity">
              <span class="stage__name">{{ authStore.profile?.name }}</span>
              <button class="btn btn--ghost btn--small" @click="copyUuid">
                <AppIcon :name="copied ? 'check' : 'copy'" :size="13" />
                {{ copied ? 'Copied' : 'Copy UUID' }}
              </button>
            </div>
            <div class="segmented stage__animations">
              <button
                v-for="option in ANIMATIONS"
                :key="option.value"
                class="segmented__option"
                :class="{ 'segmented__option--active': animation === option.value }"
                :aria-pressed="animation === option.value"
                @click="animation = option.value"
              >
                {{ option.label }}
              </button>
            </div>
            <button class="btn btn--large stage__apply" :disabled="!activeSlot || profileStore.applying" @click="handleApplyActive">
              {{ profileStore.applying ? 'Applying' : 'Apply to Minecraft' }}
            </button>
          </div>
        </section>

        <div class="profile-view__side">
          <section class="profile-view__panel">
            <header class="profile-view__panel-header">
              <h2>Wardrobe</h2>
              <span>{{ profileStore.skinSlots.length }} of {{ MAX_SLOTS }}</span>
            </header>

            <div v-if="profileStore.loading && !profileStore.skinSlots.length" class="pixel-loader">
              Loading skins
              <span class="pixel-loader__dots">
                <span class="pixel-loader__dot"></span>
                <span class="pixel-loader__dot"></span>
                <span class="pixel-loader__dot"></span>
              </span>
            </div>

            <div v-else class="wardrobe">
              <SkinSlotCard
                v-for="slot in profileStore.skinSlots"
                :key="slot.id"
                :slot="slot"
                :active="slot.id === activeSlot?.id"
                :preview-url="slot.data_url || mcHeadsSkinUrl"
                @select="handleSelectSlot(slot.id)"
                @export="handleExportSlot(slot.id)"
                @delete="pendingDelete = slot.id"
                @drag-start="draggedSlotId = slot.id"
                @drop="handleDrop(slot.id)"
              />
              <button
                v-if="profileStore.skinSlots.length < MAX_SLOTS"
                type="button"
                class="wardrobe__add"
                :disabled="profileStore.importing"
                @click="importModalOpen = true"
              >
                <AppIcon name="plus" :size="20" />
                <span>Add skin</span>
              </button>
            </div>
          </section>

          <section class="profile-view__panel">
            <header class="profile-view__panel-header">
              <h2>Minecraft capes</h2>
            </header>

            <div v-if="profileStore.capeError" class="profile-view__notice">{{ profileStore.capeError }}</div>

            <div v-if="profileStore.capesLoading && !profileStore.capesLoaded" class="pixel-loader">
              Loading capes
              <span class="pixel-loader__dots">
                <span class="pixel-loader__dot"></span>
                <span class="pixel-loader__dot"></span>
                <span class="pixel-loader__dot"></span>
              </span>
            </div>

            <div v-else-if="profileStore.capesLoaded" class="cape-grid">
              <button
                type="button"
                class="cape-card"
                :class="{ 'cape-card--active': !profileStore.activeCape }"
                :disabled="profileStore.capeSaving"
                @click="handleEquipCape(null)"
              >
                <span class="cape-card__art cape-card__art--empty"><AppIcon name="x" :size="18" /></span>
                <span class="cape-card__name">No cape</span>
              </button>
              <button
                v-for="cape in profileStore.capes"
                :key="cape.id"
                type="button"
                class="cape-card"
                :class="{ 'cape-card--active': cape.active }"
                :disabled="profileStore.capeSaving"
                @click="handleEquipCape(cape.id)"
              >
                <span
                  class="cape-card__art"
                  :style="cape.data_url ? { backgroundImage: `url(${cape.data_url})` } : undefined"
                ></span>
                <span class="cape-card__name">{{ cape.alias }}</span>
              </button>
              <p v-if="profileStore.capes.length === 0" class="cape-grid__empty">
                This account has no Minecraft capes yet.
              </p>
            </div>
          </section>
        </div>
      </div>
    </template>

    <SkinImportModal
      v-if="importModalOpen"
      :importing="profileStore.importing"
      :error="profileStore.error"
      @close="importModalOpen = false"
      @import-file="handleImportFile"
      @import-url="handleImportUrl"
      @import-username="handleImportUsername"
    />

    <ConfirmDialog
      v-if="pendingDelete"
      title="Remove skin"
      :message="`Remove “${pendingDeleteName}” from your wardrobe? You can add it again later.`"
      confirm-label="Remove"
      danger
      @cancel="pendingDelete = null"
      @confirm="handleDelete"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import SkinPreview3D from '@/components/SkinPreview3D.vue'
import SkinSlotCard from '@/components/SkinSlotCard.vue'
import SkinImportModal from '@/components/SkinImportModal.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import AppIcon from '@/components/AppIcon.vue'
import { useAuthStore } from '@/stores/auth'
import { useProfileStore } from '@/stores/profile'
import { useNotificationsStore } from '@/stores/notifications'
import type { SkinModelType } from '@/types/profile'

const MAX_SLOTS = 5
const ANIMATIONS = [
  { value: 'idle', label: 'Idle' },
  { value: 'walk', label: 'Walk' },
  { value: 'fly', label: 'Fly' }
] as const

const authStore = useAuthStore()
const profileStore = useProfileStore()
const notifications = useNotificationsStore()
const importModalOpen = ref(false)
const draggedSlotId = ref<string | null>(null)
const pendingDelete = ref<string | null>(null)
const copied = ref(false)
const animation = ref<(typeof ANIMATIONS)[number]['value']>('idle')
const facing = ref<'front' | 'back'>('front')
const preview = ref<InstanceType<typeof SkinPreview3D> | null>(null)

const activeSlot = computed(() => profileStore.activeSlot)

const pendingDeleteName = computed(
  () => profileStore.skinSlots.find((slot) => slot.id === pendingDelete.value)?.name ?? 'this skin'
)

const mcHeadsSkinUrl = computed(() =>
  authStore.profile?.id
    ? `https://mc-heads.net/skin/${authStore.profile.id}`
    : 'https://mc-heads.net/skin/MHF_Steve'
)

const previewSkinUrl = computed(
  () => profileStore.previewUrl || profileStore.currentPreviewUrl || mcHeadsSkinUrl.value
)

async function loadProfileData() {
  await authStore.check()

  if (authStore.profile) {
    await Promise.all([profileStore.load(authStore.profile.id), profileStore.loadCapes()])
  }
}

async function copyUuid() {
  if (!authStore.profile?.id) return
  try {
    await navigator.clipboard.writeText(authStore.profile.id)
    copied.value = true
    window.setTimeout(() => (copied.value = false), 1500)
  } catch {
    notifications.notifyError('Copy failed', 'The clipboard is not available right now.')
  }
}

function resetView() {
  facing.value = 'front'
  preview.value?.resetCamera()
}

function finishImport() {
  if (!profileStore.error) {
    importModalOpen.value = false
    notifications.notifySuccess('Skin added', 'It is now in your wardrobe.')
  }
}

async function handleImportFile(payload: { file: File; name: string; modelType: SkinModelType }) {
  await profileStore.importFromFile(payload.file, payload.name, payload.modelType)
  finishImport()
}

async function handleImportUrl(payload: { url: string; name: string; modelType: SkinModelType }) {
  await profileStore.importFromUrl(payload.url, payload.name, payload.modelType)
  finishImport()
}

async function handleImportUsername(payload: { username: string; name: string }) {
  await profileStore.importFromUsername(payload.username, payload.name)
  finishImport()
}

async function handleEquipCape(capeId: string | null) {
  const current = profileStore.activeCape?.id ?? null
  if (current === capeId) return
  const saved = await profileStore.equipCape(capeId)
  if (saved) {
    facing.value = capeId ? 'back' : 'front'
    notifications.notifySuccess(
      capeId ? 'Cape equipped' : 'Cape hidden',
      'Players see the change after they reload your skin.'
    )
  }
}

async function handleApplyActive() {
  if (!activeSlot.value) return
  if (await profileStore.applyActive()) {
    notifications.notifySuccess('Skin applied', 'Players see it after they rejoin.')
  }
}

async function handleExportSlot(slotId: string) {
  const savedPath = await profileStore.exportSlotToDownloads(slotId)
  if (savedPath) {
    notifications.notifySuccess('Skin exported', `Saved to ${savedPath}`, 7000)
  } else if (profileStore.error) {
    notifications.notifyError('Export failed', profileStore.error)
  }
}

async function handleDelete() {
  const slotId = pendingDelete.value
  pendingDelete.value = null
  if (slotId) await profileStore.removeSlot(slotId)
}

async function handleSelectSlot(slotId: string) {
  await profileStore.setActive(slotId)
}

function handleDrop(targetSlotId: string) {
  if (!draggedSlotId.value || draggedSlotId.value === targetSlotId) return

  const current = [...profileStore.skinSlots]
  const dragIndex = current.findIndex((slot) => slot.id === draggedSlotId.value)
  const targetIndex = current.findIndex((slot) => slot.id === targetSlotId)

  if (dragIndex < 0 || targetIndex < 0) return

  const [moved] = current.splice(dragIndex, 1)
  current.splice(targetIndex, 0, moved)

  const orderedIds = current.map((slot) => slot.id)
  profileStore.reorder(orderedIds)
  draggedSlotId.value = null
}

onMounted(loadProfileData)
</script>

<style scoped lang="scss">
.profile-view {
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.profile-view__auth {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1rem;
  padding: 2rem;
  background-color: var(--bg-secondary);
  border: 1px solid transparent;
  border-radius: var(--edge-radius);
}

.profile-view__notice {
  padding: 0.75rem 1rem;
  color: var(--danger);
  background-color: color-mix(in srgb, var(--danger) 12%, transparent);
  border-radius: var(--edge-radius);
}

.profile-view__grid {
  display: grid;
  grid-template-columns: clamp(280px, 34%, 400px) minmax(0, 1fr);
  gap: 1.25rem;
  align-items: start;
}

.stage {
  position: sticky;
  top: 0;
  display: flex;
  flex-direction: column;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  overflow: hidden;
}

.stage__view {
  position: relative;
  height: clamp(210px, calc(100vh - 25rem), 620px);
  background-color: var(--well-bg);
}

.stage__camera {
  position: absolute;
  top: 0.6rem;
  right: 0.6rem;
  display: flex;
  gap: 0.35rem;
}

.stage__panel {
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
  padding: 1rem;
}

.stage__identity {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.stage__name {
  min-width: 0;
  font-size: 1.15rem;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stage__animations {
  display: flex;

  .segmented__option {
    flex: 1;
    justify-content: center;
    text-align: center;
  }
}

.stage__apply {
  width: 100%;
  justify-content: center;
}

.profile-view__side {
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
  min-width: 0;
}

.profile-view__panel {
  padding: 1.25rem;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
}

.profile-view__panel-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 1rem;
  margin-bottom: 1rem;

  h2 {
    margin: 0;
    font-size: 1.1rem;
  }

  span {
    font-size: 0.85rem;
    color: var(--text-secondary);
  }
}

.wardrobe {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 0.75rem;
}

.wardrobe__add {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  min-height: 188px;
  font-family: var(--font-ui);
  font-size: 0.8rem;
  color: var(--text-secondary);
  background-color: transparent;
  border: 2px dashed var(--border-strong);
  border-radius: var(--edge-radius);
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background-color var(--transition-fast);

  &:hover:not(:disabled) {
    color: var(--accent);
    border-color: var(--accent);
    background-color: color-mix(in srgb, var(--accent) 8%, transparent);
  }

  &:disabled {
    opacity: 0.5;
    cursor: progress;
  }
}

.cape-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(96px, 1fr));
  gap: 0.75rem;
}

.cape-grid__empty {
  grid-column: 1 / -1;
  margin: 0;
  color: var(--text-secondary);
}

.cape-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.6rem;
  padding: 0.85rem 0.5rem 0.7rem;
  background-color: var(--bg-tertiary);
  border: 1px solid var(--border-color);
  border-radius: var(--edge-radius);
  color: var(--text-primary);
  cursor: pointer;
  transition: background-color var(--transition-fast);

  &:hover:not(:disabled) {
    background-color: var(--surface-hover);
  }

  &:disabled {
    cursor: progress;
    opacity: 0.7;
  }

  &--active {
    border-color: var(--accent);
    box-shadow: inset 0 0 0 2px var(--accent);
  }
}

.cape-card__art {
  width: 60px;
  height: 96px;
  background-color: var(--well-bg);
  background-repeat: no-repeat;
  background-size: 384px 192px;
  background-position: -6px -6px;
  image-rendering: pixelated;
  border: 1px solid var(--border-color);

  &--empty {
    display: flex;
    align-items: center;
    justify-content: center;
    color: var(--text-dim);
  }
}

.cape-card__name {
  font-size: 0.85rem;
  text-align: center;
  line-height: 1.2;
}

@media (max-width: 820px) {
  .profile-view__grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .stage {
    position: static;
  }
}
</style>
