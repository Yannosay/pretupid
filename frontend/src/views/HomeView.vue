<template>
  <div class="home">
    <section class="home__hero" :class="plain ? 'home__hero--plain' : 'surface-dark'">
      <HeroBackdrop :seed="featured?.id ?? authStore.profile?.id ?? 'pretupid'" />

      <div class="home__hero-inner">
        <div class="home__hero-copy">
          <template v-if="!authStore.authenticated">
            <h1 class="home__title">Sign in to play Minecraft</h1>
            <p class="home__lead">Pretupid uses your Microsoft account to start the game and change your skin.</p>
            <div class="home__actions">
              <button class="btn btn--large" :disabled="authStore.loading" @click="signIn">
                <AppIcon name="login" :size="18" />
                {{ authStore.loading ? 'Waiting for Microsoft' : 'Sign in with Microsoft' }}
              </button>
            </div>
          </template>

          <template v-else-if="featured">
            <h1 class="home__title home__title--instance" :title="featured.name">{{ featured.name }}</h1>
            <p class="home__lead">
              {{ loaderLabel(featured.mod_loader) }} {{ featured.minecraft_version }},
              {{ featured.last_played ? `played ${formatRelative(featured.last_played).toLowerCase()}` : 'not played yet' }}
            </p>
            <div class="home__actions">
              <PlayButton :instance-id="featured.id" size="large" />
              <RouterLink :to="{ name: 'instance-detail', params: { id: featured.id } }" class="btn btn--secondary btn--large">Manage</RouterLink>
              <DropdownMenu v-if="!settingsStore.settings.hotbar && instanceStore.instances.length > 1" align="left">
                <template #trigger="{ toggle, open: menuOpen }">
                  <button class="btn btn--secondary btn--large" aria-haspopup="menu" :aria-expanded="menuOpen" @click="toggle">
                    Switch
                    <AppIcon name="chevron-down" :size="16" />
                  </button>
                </template>
                <template #default="{ close }">
                  <button
                    v-for="instance in instanceStore.recent"
                    :key="instance.id"
                    class="menu__item home__switch-item"
                    role="menuitem"
                    @click="selectHero(instance.id, close)"
                  >
                    <InstanceIcon :instance="instance" :size="24" />
                    <span class="home__switch-name">{{ instance.name }}</span>
                    <AppIcon v-if="instance.id === featured.id" name="check" :size="14" />
                  </button>
                </template>
              </DropdownMenu>
            </div>
          </template>

          <template v-else-if="instanceStore.error && !instanceStore.loaded">
            <h1 class="home__title">Your instances could not be loaded</h1>
            <p class="home__lead">{{ instanceStore.error }}</p>
            <div class="home__actions">
              <button class="btn btn--large" :disabled="instanceStore.loading" @click="retryLoad">
                <AppIcon name="refresh" :size="16" />
                Try again
              </button>
            </div>
          </template>

          <template v-else-if="instanceStore.loaded">
            <h1 class="home__title">Create your first instance</h1>
            <p class="home__lead">Pick a Minecraft version, install a modpack, or bring your setup from another launcher.</p>
            <div class="home__actions">
              <button class="btn btn--large" @click="createOpen = true">
                <AppIcon name="plus" :size="18" />
                New instance
              </button>
              <RouterLink to="/browse?type=modpack" class="btn btn--secondary btn--large">Find a modpack</RouterLink>
            </div>
          </template>

          <div v-else class="pixel-loader">
            Loading
            <span class="pixel-loader__dots"><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /><span class="pixel-loader__dot" /></span>
          </div>
        </div>

        <div
          v-if="authStore.authenticated"
          class="home__avatar"
          title="Drag to turn, click to change skin"
          @pointerdown="onAvatarDown"
          @click="onAvatarClick"
        >
          <SkinPreview3D :skin-url="previewSkinUrl" :width="300" :height="470" compact />
        </div>
      </div>
    </section>

    <div class="home__body">
      <RouterLink
        v-if="clientPromo && featured && !setup.isPending(featured.id)"
        :to="{ name: 'instance-detail', params: { id: featured.id } }"
        class="home__promo"
      >
        <img src="@shared/branding/pretupid_logo_512x.png" alt="" class="home__promo-logo" />
        <span class="row__text">
          <span class="row__title">Add Pretupid Client to {{ featured.name }}</span>
          <span class="row__meta">Zoom, Freelook, a movable HUD, emotes and cosmetics. Free.</span>
        </span>
        <span class="btn btn--small">View</span>
      </RouterLink>

      <div class="home__columns">
        <PlayWeek v-if="authStore.authenticated && instanceStore.instances.length > 0" class="home__section" />

        <section v-if="news.length > 0" class="home__section">
          <header class="home__section-header">
            <h2 class="home__section-title">News</h2>
            <button class="home__section-link" @click="openWebsite('/news')">All news</button>
          </header>
          <div class="rows">
            <button v-for="post in news" :key="post.id" class="row home__post" @click="readingPost = post">
              <span class="row__text">
                <span class="row__title">{{ post.title }}</span>
                <span class="row__meta home__post-summary">{{ post.summary }}</span>
              </span>
              <span v-if="post.publishedAt" class="row__aside">{{ formatAge(new Date(post.publishedAt * 1000).toISOString()) }}</span>
            </button>
          </div>
        </section>
      </div>

      <section v-if="shots.length > 0" class="home__section">
        <header class="home__section-header">
          <h2 class="home__section-title">Latest screenshots</h2>
          <RouterLink to="/screenshots" class="home__section-link">All screenshots</RouterLink>
        </header>
        <div class="home__shots">
          <RouterLink v-for="shot in shots" :key="`${shot.instance_id}/${shot.file_name}`" to="/screenshots" class="home__shot" :title="shot.instance_name">
            <ScreenshotImage :shot="shot" />
          </RouterLink>
        </div>
      </section>

      <NewsReaderModal v-if="readingPost" :preview="readingPost" @close="readingPost = null" />
    </div>

    <CreateInstanceModal v-if="createOpen" @close="createOpen = false" @created="openInstance" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import PlayButton from '@/components/PlayButton.vue'
import HeroBackdrop from '@/components/HeroBackdrop.vue'
import SkinPreview3D from '@/components/SkinPreview3D.vue'
import PlayWeek from '@/components/PlayWeek.vue'
import ScreenshotImage from '@/components/ScreenshotImage.vue'
import NewsReaderModal from '@/components/NewsReaderModal.vue'
import { useSetupStore } from '@/stores/setup'
import CreateInstanceModal from '@/components/CreateInstanceModal.vue'
import DropdownMenu from '@/components/DropdownMenu.vue'
import { WEBSITE_URL } from '@/config'
import { fetchNews, listScreenshots, openExternalLink, pretupidClientStatus, type NewsPost } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useHotbarStore } from '@/stores/hotbar'
import { useInstanceStore } from '@/stores/instances'
import { useProfileStore } from '@/stores/profile'
import { useSettingsStore } from '@/stores/settings'
import { useNotificationsStore } from '@/stores/notifications'
import { formatAge, formatRelative, loaderLabel } from '@/utils/format'
import type { Instance, Screenshot } from '@/types'

defineEmits<{ (e: 'open-settings'): void }>()

const router = useRouter()
const authStore = useAuthStore()
const instanceStore = useInstanceStore()
const profileStore = useProfileStore()
const settingsStore = useSettingsStore()
const notifications = useNotificationsStore()
const createOpen = ref(false)
const hotbar = useHotbarStore()
const shots = ref<Screenshot[]>([])
const plain = computed(() => settingsStore.settings.background === 'plain')

const DEFAULT_SKIN_URL = 'https://mc-heads.net/skin/MHF_Steve'

let avatarDown: { x: number; y: number } | null = null

function onAvatarDown(event: PointerEvent) {
  avatarDown = { x: event.clientX, y: event.clientY }
}

function onAvatarClick(event: MouseEvent) {
  const start = avatarDown
  avatarDown = null
  if (start && Math.hypot(event.clientX - start.x, event.clientY - start.y) > 4) return
  router.push('/profile')
}

const news = ref<NewsPost[]>([])
const readingPost = ref<NewsPost | null>(null)
const clientPromo = ref(false)
const setup = useSetupStore()

const featured = computed(() => hotbar.selected)

function selectHero(id: string, close: () => void) {
  close()
  hotbar.select(id)
}

function openWebsite(path: string) {
  openExternalLink(`${WEBSITE_URL}${path}`).catch((e) => notifications.notifyError('Could not open the link', String(e)))
}

async function loadShots() {
  try {
    shots.value = [...(await listScreenshots())].sort((a, b) => b.taken_at.localeCompare(a.taken_at)).slice(0, 4)
  } catch {
    shots.value = []
  }
}

async function loadNews() {
  try {
    news.value = (await fetchNews()).slice(0, 3)
  } catch {
    news.value = []
  }
}

async function refreshPromo() {
  const target = featured.value
  if (!target || target.mod_loader === 'vanilla') {
    clientPromo.value = false
    return
  }
  try {
    const status = await pretupidClientStatus(target.id)
    clientPromo.value = status.supported && !status.installed && featured.value?.id === target.id
  } catch {
    clientPromo.value = false
  }
}

const previewSkinUrl = computed(
  () =>
    profileStore.activeSlot?.data_url ||
    profileStore.currentSkinDataUrl ||
    (authStore.profile?.id ? `https://mc-heads.net/skin/${authStore.profile.id}` : DEFAULT_SKIN_URL)
)

async function signIn() {
  try {
    await authStore.login()
  } catch (e) {
    notifications.notifyError('Sign-in failed', String(e))
  }
}

function openInstance(instance: Instance) {
  router.push({ name: 'instance-detail', params: { id: instance.id } })
}

function retryLoad() {
  instanceStore.load().catch(() => void 0)
}

function loadAccountData() {
  if (!authStore.authenticated) return
  instanceStore.load(instanceStore.loaded).catch(() => void 0)
  if (authStore.profile?.id && profileStore.profileId !== authStore.profile.id && !profileStore.loading) {
    profileStore.load(authStore.profile.id).catch(() => void 0)
  }
}

onMounted(() => {
  loadAccountData()
  loadNews()
  loadShots()
})

watch(() => authStore.profile?.id, loadAccountData)
watch(() => featured.value?.id, refreshPromo, { immediate: true })
watch(() => (featured.value ? setup.revision(featured.value.id) : 0), refreshPromo)
</script>

<style scoped lang="scss">
.home {
  display: flex;
  flex-direction: column;
  min-height: 100%;
}

.home__hero {
  position: relative;
  display: flex;
  align-items: flex-end;
  min-height: clamp(320px, 54vh, 520px);
  overflow: hidden;
  isolation: isolate;
}

.home__hero--plain {
  min-height: 0;
}

.home__hero-inner {
  position: relative;
  z-index: 1;
  display: flex;
  width: 100%;
  padding: 2.5rem 2.25rem 2.25rem;
}

.home__hero-copy {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
  min-width: 0;
  max-width: min(680px, 62%);
}

.home__title {
  font-size: calc(clamp(3.2rem, 6.4vw, 5.6rem) * var(--pixel-scale));
  line-height: var(--pixel-leading);
}

.home__title--instance {
  display: -webkit-box;
  overflow: hidden;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow-wrap: anywhere;
}

.home__lead {
  max-width: 460px;
  font-size: 1.02rem;
  color: var(--text-primary);
}

.home__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.6rem;
  margin-top: 0.9rem;

  :deep(.play-btn) {
    min-width: 10rem;
  }

  .btn--secondary {
    background-color: var(--bg-tertiary);

    &:hover {
      background-color: var(--surface-hover);
    }
  }
}

.home__switch-item {
  min-width: 260px;
}

.home__switch-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.home__avatar {
  position: absolute;
  right: clamp(0.5rem, 4vw, 3rem);
  bottom: -150px;
  cursor: grab;
}

.home__hero--plain .home__avatar {
  display: none;
}

.home__body {
  display: grid;
  gap: 1.75rem;
  padding: 1.75rem 2.25rem 2.5rem;
}

.home__columns {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 380px), 1fr));
  gap: 1.75rem;
}

.home__section {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  min-width: 0;
}

.home__section-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 1rem;
}

.home__section-title {
  font-family: var(--font-pixel);
  font-size: calc(1.875rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.home__section-link {
  font-size: 0.88rem;
  color: var(--text-secondary);

  &:hover {
    color: var(--text-primary);
    text-decoration: underline;
    text-underline-offset: 3px;
  }
}

.home__promo {
  display: flex;
  grid-column: 1 / -1;
  align-items: center;
  gap: 1rem;
  padding: 0.85rem 1rem;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);

  &:hover {
    background-color: var(--bg-tertiary);
  }
}

.home__promo-logo {
  width: 38px;
  height: 38px;
  image-rendering: pixelated;
}

.home__post {
  align-items: baseline;
}

.home__post-summary {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.home__shots {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.6rem;
}

.home__shot {
  overflow: hidden;
  aspect-ratio: 16 / 9;
  background-color: var(--well-bg);
  border-radius: var(--edge-radius);

  :deep(img) {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  &:hover,
  &:focus-visible {
    outline: 3px solid var(--text-primary);
    outline-offset: -3px;
  }
}

@media (max-width: 860px) {
  .home__avatar {
    display: none;
  }

  .home__hero-copy {
    max-width: none;
  }
}
</style>
