<template>
  <section class="hero">
    <div class="hero__world" aria-hidden="true">
      <ClientOnly>
        <PixelScenery seed="pretupid-website" :parallax="scroll" />
      </ClientOnly>
    </div>

    <div class="hero__content">
      <h1 class="hero__title">
        <img :src="wordmark" alt="Pretupid Launcher" width="1305" height="118" class="hero__logo-image" />
      </h1>

      <p class="hero__subtitle">
        Fabric, Quilt, Forge and NeoForge in one launcher - Pretupid! Modrinth mods and modpacks install with their dependencies,
        and the ad-free Pretupid Client brings modules, cosmetics, emoji, screenies and friends to Minecraft 1.21.2 up to 26.3!
      </p>

      <div class="hero__actions">
        <a :href="primary.url" class="btn btn--large hero__download" rel="nofollow">
          <PlatformIcon :platform="primary.id" :size="18" />
          Download for {{ primary.label }}
        </a>
        <button type="button" class="btn btn--secondary btn--large" @click="openLauncher">Open Launcher</button>
      </div>

      <nav class="hero__platforms" aria-label="Other downloads">
        <a v-for="option in others" :key="option.id" :href="option.url" class="hero__platform" rel="nofollow">
          {{ option.label }}
        </a>
        <NuxtLink to="/download" class="hero__platform">All downloads</NuxtLink>
      </nav>
    </div>

    <img
      src="/screenshots/launcher-home.webp"
      alt="The home screen of Pretupid Launcher with the last played instance, the instance list and news"
      width="1592"
      height="896"
      class="hero__shot"
      fetchpriority="high"
    />
  </section>
</template>

<script setup lang="ts">
import PixelScenery from '@ui/PixelScenery.vue'
import wordmark from '@shared/branding/pretupid_logo_full.png'
import { useLauncherBridge } from '~/composables/useLauncherBridge'
import { platformLabel, useVisitorPlatform, type VisitorPlatform } from '~/composables/useVisitorPlatform'

interface PlatformOption {
  id: VisitorPlatform
  label: string
  url: string
}

const { openLauncher } = useLauncherBridge()
const { platform } = useVisitorPlatform()

const platforms: PlatformOption[] = [
  { id: 'windows', label: platformLabel('windows'), url: '/api/download/launcher/windows' },
  { id: 'macos', label: platformLabel('macos'), url: '/api/download/launcher/macos?variant=arm64' },
  { id: 'linux', label: platformLabel('linux'), url: '/api/download/launcher/linux?variant=appimage' }
]

const primary = computed(() => platforms.find((option) => option.id === platform.value) ?? platforms[0]!)
const others = computed(() => platforms.filter((option) => option.id !== primary.value.id))

const scroll = ref(0)
let frame = 0
let reducedMotion = false

function onScroll() {
  if (frame || reducedMotion) return
  frame = requestAnimationFrame(() => {
    frame = 0
    scroll.value = Math.min(window.scrollY, 1600)
  })
}

onMounted(() => {
  reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  if (frame) cancelAnimationFrame(frame)
})
</script>

<style scoped lang="scss">
.hero {
  --hero-ink: #f4f5ff;
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3rem;
  padding: clamp(3rem, 9vh, 6rem) 0 0;
}

.hero__world {
  position: absolute;
  top: -2rem;
  bottom: 9rem;
  left: calc(50% - 50vw);
  z-index: 0;
  width: 100vw;
  overflow: hidden;
  border-bottom: 1px solid var(--border-color);
  pointer-events: none;
}

.hero__content {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1.25rem;
  width: 100%;
  max-width: 46rem;
  text-align: center;
}

.hero__title {
  width: 100%;
  margin: 0;
  line-height: 0;
}

.hero__logo-image {
  width: min(100%, 42rem);
  height: auto;
  image-rendering: pixelated;
}

.hero__subtitle {
  max-width: 42rem;
  margin: 0;
  font-size: 1.125rem;
  line-height: 1.55;
  color: var(--hero-ink);
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.7);
}

.hero__actions,
.hero__platforms {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
}

.hero__actions {
  gap: 0.75rem;
  margin-top: 0.5rem;
}

.hero__download {
  display: inline-flex;
  align-items: center;
  gap: 0.6rem;
}

.hero__platforms {
  gap: 0.25rem 1.25rem;
}

.hero__platform {
  font-size: 0.95rem;
  color: var(--hero-ink);
  text-decoration: underline;
  text-decoration-color: rgba(255, 255, 255, 0.45);
  text-underline-offset: 4px;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.7);

  &:hover {
    text-decoration-color: currentColor;
  }
}

.hero__shot {
  position: relative;
  z-index: 1;
  display: block;
  width: 100%;
  height: auto;
  border: 1px solid var(--border-strong);
  border-radius: var(--edge-radius);
}
</style>
