<template>
  <section class="hero" :class="{ 'hero--opening': opening }">
    <div ref="worldRef" class="hero__world" aria-hidden="true">
      <ClientOnly>
        <PixelScenery seed="pretupid-website" :parallax="scroll" :time="time" />
      </ClientOnly>
    </div>

    <div v-if="opening" class="hero__bars" aria-hidden="true" @animationend="opening = false" />

    <div class="hero__content">
      <h1 class="hero__title">
        <img :src="wordmark" alt="Pretupid Launcher" width="1305" height="118" class="hero__logo-image" />
      </h1>

      <p class="hero__subtitle">
        Fabric, Quilt, Forge and NeoForge in one launcher - Pretupid! Modrinth mods and modpacks install with their dependencies,
        and the ad-free Pretupid Client brings modules, cosmetics, emoji, screenies and friends to Minecraft 1.21.2 up to 26.4.1!
      </p>

      <div class="hero__actions">
        <NuxtLink to="/download" class="btn btn--large hero__download">
          <PlatformIcon :platform="primary.id" :size="18" />
          Download for {{ primary.label }}
        </NuxtLink>
        <button type="button" class="btn btn--secondary btn--large" @click="openLauncher">Open Launcher</button>
      </div>

      <nav class="hero__platforms" aria-label="Other downloads">
        <NuxtLink v-for="option in others" :key="option.id" :to="option.page" class="hero__platform">
          {{ option.label }}
        </NuxtLink>
        <NuxtLink to="/download" class="hero__platform">All downloads</NuxtLink>
      </nav>
    </div>

    <button type="button" class="hero__time" aria-label="Change the time of day" title="Change the time of day" @click="nextTime">
      <SiteIcon name="clock" :size="20" />
    </button>

    <div class="hero__window">
      <img
        src="/screenshots/launcher-home.webp"
        alt="The home screen of Pretupid Launcher with the last played instance, news and the hotbar of instances"
        width="1600"
        height="900"
        class="hero__shot"
        fetchpriority="high"
      />
    </div>
  </section>
</template>

<script setup lang="ts">
import PixelScenery from '@ui/PixelScenery.vue'
import wordmark from '@shared/branding/pretupid_logo_full.png'
import { useLauncherBridge } from '~/composables/useLauncherBridge'

const { openLauncher } = useLauncherBridge()
const { primary, others } = useLauncherDownloads()
const worldRef = ref<HTMLElement | null>(null)
const scroll = useParallax(worldRef)
const opened = useState('hero-opened', () => false)
const opening = ref(!opened.value)

onMounted(() => {
  opened.value = true
  if (window.scrollY > 0 || window.matchMedia('(prefers-reduced-motion: reduce)').matches) opening.value = false
})

const TIMES = ['dawn', 'day', 'dusk', 'night'] as const
const DAWN_HOUR = 5
const time = ref<(typeof TIMES)[number] | null>(null)

function currentTime(): number {
  const hour = new Date().getHours()
  if (hour < DAWN_HOUR || hour >= 21) return 3
  if (hour < 9) return 0
  return hour < 17 ? 1 : 2
}

function nextTime() {
  const index = time.value ? TIMES.indexOf(time.value) : currentTime()
  time.value = TIMES[(index + 1) % TIMES.length]!
}
</script>

<style scoped lang="scss">
.hero {
  --hero-ink: #f6f4ff;
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 29rem) minmax(0, 1fr);
  align-items: center;
  gap: 3.5rem;
  min-height: max(40rem, 100svh);
  margin-top: calc(-2rem - var(--navbar-height));
  padding: calc(var(--navbar-height) + 2rem) 0 5rem;
}

.hero__world {
  position: absolute;
  top: 0;
  bottom: 0;
  left: calc(50% - 50vw);
  z-index: 0;
  width: 100vw;
  overflow: hidden;
  pointer-events: none;

  &::after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(to right, rgba(20, 15, 38, 0.72), rgba(20, 15, 38, 0.1) 65%);
  }
}

.hero__bars {
  position: absolute;
  top: 0;
  left: calc(50% - 50vw);
  z-index: 3;
  width: 100vw;
  height: 100svh;
  overflow: hidden;
  pointer-events: none;

  &::before,
  &::after {
    content: '';
    position: absolute;
    right: 0;
    left: 0;
    height: 24%;
    background-color: #0b0814;
  }

  &::before {
    top: 0;
  }

  &::after {
    bottom: 0;
  }
}

@media (prefers-reduced-motion: no-preference) {
  .hero__world :deep(.scenery) {
    animation: hero-appear 0.7s ease-out both;
  }

  .hero--opening {
    .hero__bars {
      animation: hero-bars 2.2s linear both;

      &::before,
      &::after {
        animation: hero-bar 1.5s 0.7s cubic-bezier(0.7, 0, 0.2, 1) both;
      }

      &::after {
        --bar-exit: 100%;
      }
    }

    .hero__world :deep(.scenery) {
      transform-origin: 50% 100%;
      animation:
        hero-appear 0.7s ease-out both,
        hero-camera 1.8s cubic-bezier(0.2, 0, 0.1, 1) both;
    }

    .hero__window {
      animation: hero-window 1.5s 0.7s cubic-bezier(0.2, 0, 0.1, 1) both;
    }
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero__bars {
    display: none;
  }
}

@keyframes hero-bars {
  to {
    visibility: visible;
  }
}

@keyframes hero-bar {
  to {
    transform: translateY(var(--bar-exit, -100%));
  }
}

@keyframes hero-appear {
  from {
    opacity: 0;
  }
}

@keyframes hero-camera {
  from {
    transform: scale(1.35);
  }
}

@keyframes hero-window {
  from {
    transform: translateY(45svh);
  }
}

.hero__content {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1.5rem;
}

.hero__title {
  width: 100%;
  margin: 0;
  line-height: 0;
}

.hero__logo-image {
  width: 100%;
  height: auto;
  image-rendering: pixelated;
}

.hero__subtitle {
  margin: 0;
  font-size: 1.125rem;
  line-height: 1.6;
  color: var(--hero-ink);
}

.hero__actions,
.hero__platforms {
  display: flex;
  flex-wrap: wrap;
}

.hero__actions {
  gap: 0.75rem;
}

.hero__platforms {
  gap: 0.25rem 1.25rem;
}

.hero__platform {
  font-size: 0.95rem;
  color: var(--hero-ink);
  text-decoration: underline;
  text-decoration-color: rgba(255, 255, 255, 0.5);
  text-underline-offset: 4px;

  &:hover {
    text-decoration-color: currentColor;
  }
}

.hero__time {
  position: absolute;
  right: calc(50% - 50vw + 1.5rem);
  bottom: 1.5rem;
  z-index: 2;
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  padding: 0;
  color: var(--hero-ink);
  background-color: rgba(20, 15, 38, 0.7);
  border: none;
  border-radius: var(--edge-radius);
  cursor: pointer;

  &:hover {
    background-color: rgba(20, 15, 38, 0.95);
  }

  &:focus-visible {
    outline: 2px solid var(--hero-ink);
    outline-offset: 2px;
  }
}

.hero__window {
  position: relative;
  z-index: 1;
  width: max(100%, min(58rem, calc(50vw + 9rem)));
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: 10px 10px 0 rgba(10, 6, 24, 0.5);
}

.hero__shot {
  display: block;
  width: 100%;
  height: auto;
  border-radius: var(--edge-radius);
}

@media (max-width: 1000px) {
  .hero {
    grid-template-columns: minmax(0, 1fr);
    gap: 2.5rem;
    min-height: 0;
    padding: calc(var(--navbar-height) + 2rem) 0 4rem;
  }

  .hero__content {
    max-width: 38rem;
  }

  .hero__window {
    width: 100%;
    box-shadow: 6px 6px 0 rgba(10, 6, 24, 0.5);
  }
}

@media (max-width: 800px) {
  .hero {
    margin-top: -2rem;
    padding-top: 2.5rem;
  }
}
</style>
