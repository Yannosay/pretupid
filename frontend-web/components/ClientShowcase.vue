<template>
  <section class="client" aria-labelledby="client-title">
    <div class="client__sky" aria-hidden="true">
      <ClientOnly>
        <PixelScenery seed="pretupid-client-night" />
      </ClientOnly>
    </div>

    <div class="client__inner">
      <header class="client__head">
        <img src="@shared/branding/pretupid_logo_512x.png" alt="" width="64" height="64" class="client__mark" />
        <h2 id="client-title" class="section-title client__title">Pretupid Client</h2>
        <p class="client__lead">
          The Minecraft you know, with the things you always wished it had. Free, no ads, and one click away in Pretupid Launcher.
        </p>
      </header>

    </div>

    <div ref="reel" class="client__reel" :style="{ '--scenes': slides.length }">
      <div ref="frame" class="client__frame">
        <div class="client__screen">
          <img
            v-for="(slide, index) in slides"
            :key="slide.id"
            :src="slide.image"
            :alt="slide.alt"
            :aria-hidden="index !== current"
            :style="{ '--push': push(index) }"
            width="1600"
            height="900"
            loading="lazy"
            class="client__shot"
            :class="{
              'client__shot--shown': index === current || (index === previous && previous < current),
              'client__shot--fades': index === Math.max(current, previous)
            }"
          />
        </div>

        <div class="client__caption">
          <div class="client__controls">
            <div class="client__hotbar" role="tablist" aria-label="Pretupid Client features">
              <button
                v-for="(slide, index) in slides"
                :key="slide.id"
                type="button"
                role="tab"
                class="client__slot"
                :class="{ 'client__slot--active': index === current }"
                :aria-selected="index === current"
                :aria-label="slide.title"
                :title="slide.title"
                @click="select(index)"
              >
                <SiteIcon :name="slide.icon" :size="22" />
              </button>
            </div>
            <button type="button" class="client__skip" @click="skip">
              Skip
              <SiteIcon name="arrow-down" :size="18" />
            </button>
          </div>

          <div class="client__detail" :aria-live="pinned ? 'off' : 'polite'">
            <div>
              <h3 class="client__detail-title">{{ active.title }}</h3>
              <p class="client__detail-text">{{ active.text }}</p>
            </div>
            <span class="client__key">{{ active.key }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="client__inner">
      <div class="client__versions" aria-label="Supported Minecraft versions">
        <span class="client__versions-label">Runs on Minecraft</span>
        <span v-for="version in versions" :key="version" class="client__version">{{ version }}</span>
      </div>

      <div class="client__actions">
        <NuxtLink to="/download#client" class="btn btn--large">
          Download Pretupid Client
        </NuxtLink>
        <NuxtLink to="/features#client" class="client__link">Every module and feature</NuxtLink>
      </div>
      <p class="client__note">
        Needs Fabric Loader and Fabric API. In Pretupid Launcher, turn on Install Pretupid Client in any Fabric instance and it picks the right version for you.
      </p>
    </div>
  </section>
</template>

<script setup lang="ts">
import PixelScenery from '@ui/PixelScenery.vue'
import type { SiteIconName } from '~/components/SiteIcon.vue'

interface DownloadInfo {
  client: { version: string; minecraft: string; minecraftVersions?: string[] } | null
}

interface Slide {
  id: string
  icon: SiteIconName
  title: string
  text: string
  key: string
  image: string
  alt: string
}

const slides: Slide[] = [
  {
    id: 'cosmetics',
    icon: 'palette',
    title: 'Cosmetics everyone sees',
    text: 'Capes that move with you, wings, hats, pets, trails and a nametag you style yourself. Every Pretupid player sees them.',
    key: 'Right Shift, then Cosmetics',
    image: '/screenshots/client-ingame.webp',
    alt: 'A player with a crown, angel wings, a baby dragon pet and a styled nametag in a cherry grove, with FPS, keystrokes and armor on the HUD'
  },
  {
    id: 'emoji',
    icon: 'smile',
    title: 'Emoji in chat',
    text: 'Type :sob: or pick one from the button. Pretupid players see real emoji; everyone else just sees your words.',
    key: 'Type :name: in chat',
    image: '/screenshots/client-emoji.webp',
    alt: 'Minecraft chat in a cherry grove with pickaxe, fire, crying and laughing emoji'
  },
  {
    id: 'screenies',
    icon: 'image',
    title: 'Screenies and memes',
    text: 'Grab a screenshot without the HUD at up to three times your screen size and add filters and text. The Meme Editor retakes your shot from funny camera angles.',
    key: 'F4 and F7',
    image: '/screenshots/client-screenie.webp',
    alt: 'The Meme Editor with a face close-up of a player, a creeper right behind them and the caption When you hear Ssssssss'
  },
  {
    id: 'cinematic',
    icon: 'video',
    title: 'Freecam and Cinematic Studio',
    text: 'Fly the camera freely, build shots from keyframes or templates like orbit and dolly zoom, and render them as frames for your videos.',
    key: 'F6, K and J',
    image: '/screenshots/client-cinematic.webp',
    alt: 'Cinematic Studio with an orbit template drawn as a circle of keyframes in a cherry grove and the timeline below'
  },
  {
    id: 'waypoints',
    icon: 'map-pin',
    title: 'Waypoints',
    text: 'Coloured markers in the world with their distance, death points that clear themselves and Nether coordinates worked out for you.',
    key: 'N',
    image: '/screenshots/client-waypoints.webp',
    alt: 'Waypoint pins with light beams for Home, a diamond mine and villager trades in a cherry grove'
  },
  {
    id: 'menu',
    icon: 'layers',
    title: 'Everything in one menu',
    text: 'Modules, cosmetics, friends, skins, profiles and news, in a menu that looks like it belongs in Minecraft.',
    key: 'Right Shift',
    image: '/screenshots/client-menu.webp',
    alt: 'The Pretupid menu showing the cosmetics tab with nametag presets'
  }
]

const reel = ref<HTMLElement | null>(null)
const frame = ref<HTMLElement | null>(null)
const { current, previous, pinned, select, skip, push } = useSceneReel(reel, frame, slides.length)
const active = computed(() => slides[current.value]!)

const { data: info } = useFetch<DownloadInfo>('/api/download/info', { lazy: true, server: false })
const versions = computed(() => {
  const list = info.value?.client?.minecraftVersions
  const shown = list && list.length > 0 ? [...list] : ['1.21.2', '1.21.3', '1.21.4', '1.21.5', '1.21.6', '1.21.7', '1.21.8', '1.21.9', '1.21.10', '1.21.11', '26.1', '26.1.1', '26.1.2', '26.2', '26.3', '26.4', '26.4.1']
  return shown.sort(compareVersions)
})

function compareVersions(a: string, b: string): number {
  const left = a.split('.').map(Number)
  const right = b.split('.').map(Number)
  for (let i = 0; i < Math.max(left.length, right.length); i++) {
    const difference = (left[i] ?? 0) - (right[i] ?? 0)
    if (difference !== 0) return difference
  }
  return 0
}
</script>

<style scoped lang="scss">
.client {
  --client-ink: #f6f4ff;
  --client-muted: #c6bfe0;
  position: relative;
  padding: 6rem 0;
  color: var(--client-ink);
}

.client__sky {
  position: absolute;
  inset: 0 calc(50% - 50vw);
  overflow: hidden;
  background-color: #14102a;
  pointer-events: none;

  &::after {
    content: '';
    position: absolute;
    inset: 0;
    background-color: rgba(20, 15, 38, 0.72);
  }
}

.client__inner {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2rem;
}

.client__head {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 0.5rem 1rem;
}

.client__mark {
  width: 56px;
  height: 56px;
}

.client__lead {
  grid-column: 1 / -1;
  max-width: 42rem;
  margin: 0;
  font-size: 1.125rem;
  color: var(--client-muted);
}

.client__reel {
  position: relative;
  margin: 2rem 0;
}

.client__screen {
  position: relative;
  isolation: isolate;
  aspect-ratio: 16 / 9;
  overflow: hidden;
  background-color: #14102a;
  border-radius: var(--edge-radius);
  box-shadow: 10px 10px 0 rgba(10, 6, 24, 0.55);
}

.client__shot {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0;
}

.client__shot--shown {
  opacity: 1;
}

@media (prefers-reduced-motion: no-preference) {
  .client__shot--fades {
    transition: opacity 0.35s linear;
  }
}

.client__caption {
  position: relative;
  padding: 0 1.5rem;
}

.client__hotbar {
  display: flex;
  gap: 4px;
  width: max-content;
  margin-top: -34px;
  padding: 6px;
  background-color: #2b283b;
  border-radius: var(--edge-radius);
  box-shadow: 0 4px 0 #14102a;
}

.client__skip {
  display: none;
}

.client__slot {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  padding: 0;
  color: var(--client-muted);
  background-color: #181622;
  border: 2px solid transparent;
  border-radius: var(--edge-radius);
  cursor: pointer;

  &:hover {
    color: var(--client-ink);
    background-color: #38344d;
  }

  &:focus-visible {
    outline: 2px solid var(--client-ink);
    outline-offset: 1px;
  }
}

.client__slot--active,
.client__slot--active:hover {
  color: var(--accent);
  background-color: #38344d;
  border-color: var(--client-ink);
}

.client__detail {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 1.5rem;
  width: 100%;
  min-height: 7rem;
  margin-top: 1.75rem;
}

.client__detail-title {
  margin: 0 0 0.5rem;
  font-family: var(--font-pixel);
  font-size: calc(2.5rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.client__detail-text {
  max-width: 44rem;
  margin: 0;
  color: var(--client-muted);
}

.client__key {
  flex: none;
  padding: 0.35rem 0.75rem calc(0.35rem + 3px);
  font-size: 0.95rem;
  font-weight: 600;
  background-color: #38344d;
  border-radius: var(--edge-radius);
  box-shadow: var(--slab);
}

.client__versions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
}

.client__versions-label {
  margin-right: 0.6rem;
  font-weight: 600;
}

.client__version {
  padding: 0.2rem 0.55rem;
  font-size: 0.9rem;
  color: var(--client-muted);
  background-color: #181622;
  border-radius: var(--edge-radius);
}

.client__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1.25rem;
}

.client__link {
  color: var(--client-ink);
  text-underline-offset: 4px;
}

.client__note {
  max-width: 44rem;
  margin: 0;
  font-size: 0.95rem;
  color: var(--client-muted);
}

@media (min-width: 801px) and (min-height: 640px) and (prefers-reduced-motion: no-preference) {
  .client__reel {
    height: calc(100vh - var(--navbar-height) + var(--scenes) * 18vh);
    margin: 3rem calc(50% - 50vw) 5rem;
  }

  .client__frame {
    --caption-height: 11rem;
    --screen-height: calc(100vh - var(--navbar-height) - var(--caption-height));
    position: sticky;
    top: var(--navbar-height);
    height: calc(100vh - var(--navbar-height));
    background-color: #14102a;
  }

  .client__screen {
    width: min(100%, calc(var(--screen-height) * 2.25));
    height: var(--screen-height);
    margin: 0 auto;
    aspect-ratio: auto;
    border-radius: 0;
    box-shadow: none;
  }

  .client__shot {
    object-position: center 20%;
    transform: scale(calc(1 + var(--push) * 0.05));
    transform-origin: 50% 40%;
  }

  .client__caption {
    display: flex;
    flex-direction: row-reverse;
    align-items: center;
    justify-content: space-between;
    gap: 2.5rem;
    max-width: 1200px;
    height: var(--caption-height);
    margin: 0 auto;
  }

  .client__controls {
    display: flex;
    flex: none;
    align-items: center;
    gap: 0.75rem;
  }

  .client__hotbar {
    flex: none;
    margin-top: 0;
  }

  .client__skip {
    display: inline-flex;
    align-items: center;
    gap: 0.35rem;
    padding: 0.6rem 0.75rem;
    font: inherit;
    font-weight: 600;
    color: var(--client-muted);
    background: none;
    border: 0;
    border-radius: var(--edge-radius);
    cursor: pointer;

    &:hover {
      color: var(--client-ink);
      background-color: #38344d;
    }

    &:focus-visible {
      outline: 2px solid var(--client-ink);
      outline-offset: 1px;
    }
  }

  .client__detail {
    flex-direction: column;
    justify-content: center;
    gap: 0.75rem;
    min-height: 0;
    margin-top: 0;
  }

  .client__detail-title {
    margin-bottom: 0.4rem;
  }
}

@media (min-aspect-ratio: 17 / 10) and (min-width: 801px) and (min-height: 640px) and (prefers-reduced-motion: no-preference) {
  .client__screen {
    mask-image: linear-gradient(to right, transparent, #000 5%, #000 95%, transparent);
  }
}

@media (max-width: 720px) {
  .client {
    padding: 4rem 0;
  }

  .client__caption {
    padding: 0;
  }

  .client__hotbar {
    justify-content: space-between;
    width: auto;
    margin-top: 1rem;
    box-shadow: none;
  }

  .client__slot {
    flex: 1;
    width: auto;
    height: 44px;
  }

  .client__detail {
    flex-direction: column;
    min-height: 13rem;
    margin-top: 1.25rem;
  }
}
</style>
