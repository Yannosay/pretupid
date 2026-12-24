import { DEFAULT_PAGE_TRANSITION, type PageTransition } from '@ui/pageTransition'

export function usePageTransition() {
  return useState<PageTransition>('page-transition', () => DEFAULT_PAGE_TRANSITION)
}
