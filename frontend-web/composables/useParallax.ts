import type { Ref } from 'vue'

const MAX_OFFSET = 1600

export function useParallax(target: Ref<HTMLElement | null>) {
  const offset = ref(0)
  let frame = 0

  function measure() {
    frame = 0
    const top = target.value?.getBoundingClientRect().top ?? 0
    offset.value = Math.max(0, Math.min(MAX_OFFSET, -top))
  }

  function schedule() {
    if (!frame) frame = requestAnimationFrame(measure)
  }

  onMounted(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    measure()
    window.addEventListener('scroll', schedule, { passive: true })
    window.addEventListener('resize', schedule, { passive: true })
  })

  onBeforeUnmount(() => {
    window.removeEventListener('scroll', schedule)
    window.removeEventListener('resize', schedule)
    if (frame) cancelAnimationFrame(frame)
  })

  return offset
}
