<template>
  <div class="film">
    <img :src="`/film/${name}.webp`" alt="" width="1600" height="900" class="film__layer" loading="lazy" />
    <video
      v-if="moving"
      ref="videoRef"
      class="film__layer film__video"
      :class="{ 'film__video--ready': ready }"
      muted
      loop
      playsinline
      disablepictureinpicture
      preload="auto"
      aria-hidden="true"
      tabindex="-1"
      @playing="ready = true"
    >
      <source :src="`/film/${name}-small.mp4`" type="video/mp4" media="(max-width: 800px)" />
      <source :src="`/film/${name}.webm`" type="video/webm" />
      <source :src="`/film/${name}.mp4`" type="video/mp4" />
    </video>
    <div class="film__shade" />
    <button v-if="moving && ready" type="button" class="film__toggle" :aria-label="paused ? 'Play video' : 'Pause video'" :title="paused ? 'Play video' : 'Pause video'" @click="toggle">
      <SiteIcon :name="paused ? 'play' : 'pause'" :size="16" />
    </button>
  </div>
</template>

<script setup lang="ts">
defineProps<{ name: string }>()

const videoRef = ref<HTMLVideoElement | null>(null)
const moving = ref(false)
const ready = ref(false)
const paused = ref(false)
let visible = false
let observer: IntersectionObserver | null = null

function wantsStillImage(): boolean {
  const connection = (navigator as Navigator & { connection?: { saveData?: boolean } }).connection
  return connection?.saveData === true || window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

function sync() {
  const video = videoRef.value
  if (!video) return
  if (visible && !paused.value) {
    video.muted = true
    video.play().catch(() => undefined)
  } else {
    video.pause()
  }
}

function toggle() {
  paused.value = !paused.value
  sync()
}

onMounted(async () => {
  if (wantsStillImage()) return
  observer = new IntersectionObserver(
    ([entry]) => {
      visible = entry?.isIntersecting ?? false
      sync()
    },
    { rootMargin: '200px' }
  )
  moving.value = true
  await nextTick()
  if (videoRef.value) observer.observe(videoRef.value)
})

onBeforeUnmount(() => observer?.disconnect())
</script>

<style scoped lang="scss">
.film {
  position: absolute;
  inset: 0;
  overflow: hidden;
  background-color: #14102a;
}

.film__layer {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: var(--film-focus, 50% 50%);
}

.film__video {
  opacity: 0;
  transition: opacity 0.8s linear;
}

.film__video--ready {
  opacity: 1;
}

.film__shade {
  position: absolute;
  inset: 0;
  background: var(--film-shade, none);
}

.film__toggle {
  position: absolute;
  inset: var(--film-toggle-inset, auto 1.5rem 1.5rem auto);
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  padding: 0;
  color: #f6f4ff;
  background-color: rgba(20, 15, 38, 0.6);
  border: none;
  border-radius: var(--edge-radius);
  cursor: pointer;

  &:hover {
    background-color: rgba(20, 15, 38, 0.85);
  }

  &:focus-visible {
    outline: 2px solid #f6f4ff;
    outline-offset: 2px;
  }
}
</style>
