<template>
  <div class="home">
    <HeroSection />

    <section id="features" class="home__section">
      <header class="section-head">
        <h2 class="section-title">FREE OF PRICE AND ADS</h2>
        <p class="section-text">
          Open Source and makes no revenue -- though supporting the project is appreciated!
        </p>
      </header>

      <div v-for="spotlight in spotlights" :key="spotlight.title" class="home__spotlight">
        <div class="home__spotlight-copy">
          <h3 class="home__spotlight-title">{{ spotlight.title }}</h3>
          <p v-for="line in spotlight.text" :key="line" class="home__spotlight-text">{{ line }}</p>
        </div>
        <component :is="spotlight.demo" class="home__demo" />
      </div>
    </section>

    <section class="home__section home__theatre" aria-labelledby="menu-editor-title">
      <header class="section-head">
        <h2 id="menu-editor-title" class="section-title">Build your own main menu</h2>
        <p class="section-text">
          Pretupid Client comes with a main menu editor. Try it here: drag, stretch and rotate anything, then paste the code into the editor in the game.
        </p>
      </header>
      <ClientOnly>
        <MenuEditorDemo />
        <template #fallback><div class="home__studio-placeholder" /></template>
      </ClientOnly>
    </section>

    <section class="home__section">
      <div class="home__features-grid">
        <FeatureCard
          v-for="feature in highlightedFeatures"
          :key="feature.title"
          :icon="feature.icon"
          :title="feature.title"
          :description="feature.description"
        />
      </div>
      <NuxtLink to="/features" class="btn btn--secondary home__more">See all features</NuxtLink>
    </section>

    <ClientShowcase />

    <WardrobeSection />

    <section class="home__gallery" aria-labelledby="gallery-title">
      <header class="section-head">
        <h2 id="gallery-title" class="section-title">See before you install it</h2>
      </header>
      <div class="home__gallery-grid">
        <figure v-for="shot in screenshots" :key="shot.src" class="home__figure">
          <div class="home__screen"><img :src="shot.src" :alt="shot.alt" width="1728" height="1080" loading="lazy" class="home__shot" :style="{ '--focus': shot.focus }" /></div>
          <figcaption class="home__caption">
            <strong>{{ shot.title }}</strong>
            <span>{{ shot.text }}</span>
          </figcaption>
        </figure>
      </div>
    </section>

    <section class="home__trust">
      <div class="home__trust-copy">
        <h2 class="section-title">It's the bare minimum</h2>
        <p class="section-text">
          Every file is checksum-verified, your sign-in is encrypted, modpacks cannot touch files outside their folder,
          and the launcher has no analytics.
        </p>
        <NuxtLink to="/security" class="btn btn--secondary home__trust-link">How we keep you safe</NuxtLink>
      </div>
      <ul class="home__trust-list">
        <li><SiteIcon name="check" :size="18" />Verified downloads</li>
        <li><SiteIcon name="lock" :size="18" />Encrypted sign-in</li>
        <li><SiteIcon name="shield" :size="18" />Modpacks stay in their folder</li>
        <li><SiteIcon name="key" :size="18" />Signed updates</li>
        <li><SiteIcon name="eye-off" :size="18" />No telemetry</li>
      </ul>
    </section>

    <section class="home__faq">
      <header class="section-head">
        <h2 class="section-title">(Probably) asked questions</h2>
      </header>

      <FaqAccordion :items="faqItems" />
    </section>

    <ClosingScene />
  </div>
</template>

<script setup lang="ts">
import { CrashFinderDemo, SandboxDemo, SnapshotDemo } from '#components'
import { highlightedFeatures } from '~/composables/features'

const spotlights = [
  {
    title: 'Mods that cannot touch your PC',
    text: [
      'Mods are programs, and a bad one can read your files, passwords and saved logins. Sandbox Mode (beta) runs Minecraft in a Windows AppContainer, so mods only reach the instance they belong to.',
      'Turn it on per instance in its settings. Windows only for now.'
    ],
    demo: SandboxDemo
  },
  {
    title: 'An update broke it? Go back',
    text: [
      'Pretupid takes a snapshot of your mods and configs before it updates them. Restore any of them and the instance is back to how it was, worlds untouched.'
    ],
    demo: SnapshotDemo
  },
  {
    title: 'Find the mod that crashes your game',
    text: [
      'Pretupid checks for missing dependencies, duplicates and mods for the wrong version. If nothing stands out, it switches off half of your mods at a time and asks if the game still crashes, until one is left.'
    ],
    demo: CrashFinderDemo
  }
]

const screenshots = [
  {
    src: '/screenshots/launcher-browse.webp',
    alt: 'Browsing Modrinth mods inside Pretupid Launcher',
    title: 'Browse Modrinth',
    focus: '32% 72%',
    text: 'Mods, modpacks, resource packs and shaders install straight into an instance, with their dependencies.'
  },
  {
    src: '/screenshots/launcher-library.webp',
    alt: 'The instance library in Pretupid Launcher',
    title: 'Your library',
    focus: '24% 52%',
    text: 'Every instance with its loader, version and playtime, ready to launch in one click.'
  }
]

const faqItems = [
  {
    question: 'Is Pretupid Launcher free?',
    answer: 'Yep. Pretupid Launcher is completely free to use and open source under the GNU AGPL-3.0 license.'
  },
  {
    question: 'Is it safe to use?',
    answer:
      'Yes, it is safe to use, specifically explained in the Security Section. Windows may display a warning when installing the launcher, but this is because I did not pay the $99/year Microsoft developer fee to get a verified publisher certificate. (I am not rich :P)'
  },
  {
    question: 'What does Sandbox Mode protect?',
    answer:
      'It keeps mods away from your documents, browser data and other programs. Mods can still use the internet and your Minecraft session while you play, and change files inside that one instance. Links and folders do not open from inside the game while it is on. It is a beta for Windows 10 and 11.'
  },
  {
    question: 'Can I bring my instances from another launcher?',
    answer: 'Yes. Library, Import from launcher finds your Modrinth App, Prism Launcher, MultiMC and CurseForge instances and copies them. The originals stay as they are.'
  },
  {
    question: 'Does it collect any data?',
    answer:
      "The launcher has no telemetry and no analytics. Pretupid Client's online features (friends, cosmetics and news) need your Minecraft name and UUID, and you can turn presence sharing off in its settings."
  },
  {
    question: 'What does Pretupid Client add?',
    answer:
      'Performance tweaks, a movable HUD with more than 30 elements, zoom, Freecam, cosmetics and a nametag style other players can see, emotes, chat emoji, screenies and memes, a camera path editor, a main menu editor, friends with chat and invites, and an in-game skin library. It runs on Minecraft 1.21.2 up to 26.4.1. Install it from any Fabric instance in the launcher.'
  },
  {
    question: 'Will Pretupid Client get me banned on servers?',
    answer:
      'The Pretupid Client has no cheats. Modules a server does not allow pause automatically while you play there, and server owners can turn them off themselves (the module IDs are listed in game with /pretupid serverrules) or ask us to add rules for their server. Not all servers may turn off modules, so check the rules before joining a server with Pretupid Client.'
  },
  {
    question: 'Which systems are supported?',
    answer: 'Windows 10 and 11, macOS 11 or newer on Apple Silicon and Intel, and 64-bit Linux as AppImage, .deb or .rpm.'
  },
  {
    question: 'Does it support mods?',
    answer:
      'Yes. Fabric, Quilt, Forge, and NeoForge are supported, and the official Modrinth Library is built in. You can install mods manually into an instance, or, install modpacks.'
  },
  {
    question: 'Which Minecraft versions are supported?',
    answer:
      'Vanilla Minecraft from the earliest releases through the latest ones, plus any Fabric, Quilt, Forge, or NeoForge loader version compatible with the selected Minecraft release.'
  },
  {
    question: 'Is it affiliated with Mojang or Microsoft?',
    answer:
      'Nope, Pretupid Launcher is not an official Minecraft service and is not approved by or associated with Mojang or Microsoft.'
  },
  {
    question: 'How do I install Java?',
    answer:
      'The launcher detects the required Java major version from the Minecraft version you have selected and installs a matching runtime from Adoptium automatically if you do not have it. You can still install Java manually though.'
  }
]
</script>

<style scoped lang="scss">
.home {
  display: flex;
  flex-direction: column;
  gap: 7rem;
}

.home__section,
.home__gallery {
  display: flex;
  flex-direction: column;
  gap: 2.5rem;
}

.home__studio-placeholder {
  aspect-ratio: 16 / 10.6;
  background-color: var(--bg-secondary);
}

.home__theatre {
  isolation: isolate;

  .section-head {
    align-items: center;
    text-align: center;
  }

  .section-text {
    color: var(--text-primary);
  }

  .section-title {
    font-size: clamp(2.5rem * var(--pixel-scale), 6vw * var(--pixel-scale), 5.5rem * var(--pixel-scale));
  }
}

.home__spotlight {
  display: grid;
  grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
  align-items: center;
  gap: 1.5rem 3.5rem;

  &:nth-of-type(odd) {
    grid-template-columns: minmax(0, 7fr) minmax(0, 5fr);
  }

  &:nth-of-type(odd) .home__spotlight-copy {
    order: 1;
  }
}

.home__spotlight-copy {
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
}

.home__spotlight-title {
  margin: 0;
  font-family: var(--font-pixel);
  font-size: calc(2.5rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
  text-wrap: balance;
}

.home__spotlight-text {
  margin: 0;
  color: var(--text-secondary);
}

.home__screen {
  overflow: hidden;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: 8px 8px 0 var(--shadow-color);
}

.home__shot {
  display: block;
  width: 100%;
  height: auto;
}

@supports (animation-timeline: view()) {
  @media (prefers-reduced-motion: no-preference) {
    .home__demo {
      animation: home-shot linear both;
      animation-timeline: view();
      animation-range: entry 0% cover 30%;
    }

    .home__screen {
      view-timeline: --home-screen block;
    }

    .home__shot {
      transform-origin: var(--focus);
      animation: home-pull-back linear both;
      animation-timeline: --home-screen;
      animation-range: cover 5% cover 42%;
    }
  }
}

@keyframes home-pull-back {
  from {
    transform: scale(2.4);
  }
}

@keyframes home-shot {
  from {
    transform: translateY(4rem) scale(0.94);
  }
}

.home__features-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr));
  gap: 2rem 2.5rem;
}

.home__more {
  align-self: flex-start;
}

.home__gallery-grid {
  display: grid;
  gap: 4.5rem;
}

.home__gallery {
  width: min(100vw - 6rem, 84rem);
  margin-inline: calc(50% - min(50vw - 3rem, 42rem));
}

.home__figure {
  display: flex;
  flex-direction: column-reverse;
  gap: 1.25rem;
  margin: 0;
}

.home__caption {
  display: flex;
  flex-direction: column;
  color: var(--text-secondary);

  strong {
    font-family: var(--font-pixel);
    font-size: calc(2.5rem * var(--pixel-scale));
    font-weight: 400;
    line-height: 1.2;
    color: var(--text-primary);
  }
}

.home__trust {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
  align-items: center;
  gap: 2rem 3rem;
  padding: 2.5rem;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: var(--ledge);
}

.home__trust-copy {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1rem;
}

.home__trust-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;

  li {
    display: flex;
    align-items: center;
    gap: 0.85rem;
    padding: 0.7rem 1rem;
    background-color: var(--well-bg);
    border-radius: var(--edge-radius);
    box-shadow: var(--well);
  }

  .site-icon {
    color: var(--accent);
  }
}

.home__faq {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 2fr);
  align-items: start;
  gap: 2rem 3rem;
}

@media (max-width: 860px) {
  .home {
    gap: 4.5rem;
  }

  .home__spotlight,
  .home__spotlight:nth-of-type(odd),
  .home__trust,
  .home__faq {
    grid-template-columns: minmax(0, 1fr);
  }

  .home__spotlight:nth-of-type(odd) .home__spotlight-copy {
    order: 0;
  }

  .home__trust {
    padding: 1.5rem;
  }

  .home__gallery {
    width: 100%;
    margin-inline: 0;
  }

  .home__shot {
    height: 30rem;
    object-fit: cover;
    object-position: left top;
  }
}
</style>
