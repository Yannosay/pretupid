import type { Ref } from 'vue'

const PINNED_QUERY = '(min-width: 801px) and (min-height: 640px) and (prefers-reduced-motion: no-preference)'
const AUTOPLAY_INTERVAL = 6000
const LANDING_POINT = 0.5

export function useSceneReel(reel: Ref<HTMLElement | null>, frame: Ref<HTMLElement | null>, count: number) {
  const current = ref(0)
  const previous = ref(0)
  const position = ref(0)
  const pinned = ref(false)
  let query: MediaQueryList | null = null
  let timer: ReturnType<typeof setInterval> | null = null
  let request = 0
  let autoplay = true

  function show(index: number) {
    if (index === current.value) return
    previous.value = current.value
    current.value = index
  }

  function track() {
    if (!reel.value || !frame.value) return null
    const box = reel.value.getBoundingClientRect()
    const stickyTop = Number.parseFloat(getComputedStyle(frame.value).top) || 0
    return { offset: stickyTop - box.top, travel: Math.max(1, box.height - frame.value.offsetHeight) }
  }

  function measure() {
    request = 0
    const state = pinned.value ? track() : null
    if (!state) return
    position.value = Math.min(1, Math.max(0, state.offset / state.travel)) * count
    show(Math.min(count - 1, Math.floor(position.value)))
  }

  function schedule() {
    if (pinned.value && !request) request = requestAnimationFrame(measure)
  }

  function updateMode() {
    pinned.value = query?.matches ?? false
    position.value = 0
    schedule()
  }

  function select(index: number) {
    autoplay = false
    const state = pinned.value ? track() : null
    if (!state) {
      show(index)
      return
    }
    const target = (state.travel * (index + LANDING_POINT)) / count
    window.scrollTo({ top: window.scrollY + target - state.offset, behavior: 'smooth' })
  }

  function skip() {
    if (!reel.value || !frame.value) return
    const stickyTop = Number.parseFloat(getComputedStyle(frame.value).top) || 0
    window.scrollTo({ top: window.scrollY + reel.value.getBoundingClientRect().bottom - stickyTop, behavior: 'smooth' })
  }

  function push(index: number) {
    return Math.min(1, Math.max(0, position.value - index))
  }

  onMounted(() => {
    autoplay = !window.matchMedia('(prefers-reduced-motion: reduce)').matches
    query = window.matchMedia(PINNED_QUERY)
    query.addEventListener('change', updateMode)
    updateMode()
    window.addEventListener('scroll', schedule, { passive: true })
    window.addEventListener('resize', schedule, { passive: true })
    timer = setInterval(() => {
      if (autoplay && !pinned.value && !document.hidden) show((current.value + 1) % count)
    }, AUTOPLAY_INTERVAL)
  })

  onBeforeUnmount(() => {
    query?.removeEventListener('change', updateMode)
    window.removeEventListener('scroll', schedule)
    window.removeEventListener('resize', schedule)
    if (timer) clearInterval(timer)
    if (request) cancelAnimationFrame(request)
  })

  return { current, previous, pinned, select, skip, push }
}
