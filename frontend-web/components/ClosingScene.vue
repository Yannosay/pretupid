<template>
  <section class="closing" aria-label="Download Pretupid">
    <FilmBackdrop name="flight" class="closing__film" />
    <div class="closing__content">
      <img :src="wordmark" alt="Pretupid Launcher" width="1305" height="118" loading="lazy" class="closing__logo" />
      <a :href="primary.url" class="btn btn--large" rel="nofollow">
        <PlatformIcon :platform="primary.id" :size="18" />
        Download for {{ primary.label }}
      </a>
    </div>
  </section>
</template>

<script setup lang="ts">
import wordmark from '@shared/branding/pretupid_logo_full.png'

const { primary } = useLauncherDownloads()
</script>

<style scoped lang="scss">
.closing {
  position: relative;
  display: grid;
  place-items: center;
  min-height: min(46rem, 90svh);
  margin-bottom: -7rem;
}

.closing__film {
  --film-toggle-inset: auto auto 1.5rem 1.5rem;
  --film-shade:
    linear-gradient(to bottom, var(--bg-primary), transparent 30%), linear-gradient(to top, rgba(20, 15, 38, 0.6), transparent 40%),
    linear-gradient(rgba(20, 15, 38, 0.3), rgba(20, 15, 38, 0.3));
  inset: 0 calc(50% - 50vw);
}

.closing__content {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2rem;
  width: 100%;
}

.closing__logo {
  width: min(100%, 44rem);
  height: auto;
  image-rendering: pixelated;
}
</style>
