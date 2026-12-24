export type PageTransition = 'blur' | 'slide' | 'fade' | 'none'

export const DEFAULT_PAGE_TRANSITION: PageTransition = 'blur'

export const PAGE_TRANSITIONS: { value: PageTransition; label: string }[] = [
  { value: 'blur', label: 'Blur' },
  { value: 'slide', label: 'Slide' },
  { value: 'fade', label: 'Fade' },
  { value: 'none', label: 'Off' }
]

export function isPageTransition(value: unknown): value is PageTransition {
  return PAGE_TRANSITIONS.some((option) => option.value === value)
}

function position(path: string, order: readonly string[]): number {
  const index = order.findIndex((entry) => entry !== '/' && (path === entry || path.startsWith(`${entry}/`)))
  return index < 0 ? order.indexOf('/') : index
}

export function pageDirection(from: string, to: string, order: readonly string[]): 1 | -1 {
  const start = position(from, order)
  const end = position(to, order)
  if (start === end) return to.split('/').length < from.split('/').length ? -1 : 1
  return end < start ? -1 : 1
}

export function applyPageDirection(from: string, to: string, order: readonly string[]) {
  document.documentElement.style.setProperty('--page-direction', String(pageDirection(from, to, order)))
}
