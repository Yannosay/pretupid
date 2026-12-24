import type { Directive } from 'vue'

type CloseHandler = () => void

interface BackdropState {
  handler: CloseHandler | undefined
  pressedOnBackdrop: boolean
  onPointerDown: (event: PointerEvent) => void
  onClick: (event: MouseEvent) => void
}

const LEAVE_MS = 160

function copyState(from: Element, to: Element) {
  if (from.scrollTop) to.scrollTop = from.scrollTop
  if (from instanceof HTMLInputElement && to instanceof HTMLInputElement && from.type !== 'file') {
    to.value = from.value
    to.checked = from.checked
  } else if (from instanceof HTMLTextAreaElement && to instanceof HTMLTextAreaElement) {
    to.value = from.value
  } else if (from instanceof HTMLSelectElement && to instanceof HTMLSelectElement) {
    to.selectedIndex = from.selectedIndex
  } else if (from instanceof HTMLCanvasElement && to instanceof HTMLCanvasElement && from.width && from.height) {
    to.getContext('2d')?.drawImage(from, 0, 0)
  }
}

function playLeave(el: HTMLElement) {
  const still = document.documentElement.dataset.transition === 'none' || window.matchMedia('(prefers-reduced-motion: reduce)').matches
  if (still || !el.isConnected || el.parentElement?.closest('[data-leaving]')) return
  el.dataset.leaving = ''
  const ghost = el.cloneNode(true) as HTMLElement
  ghost.classList.add('modal-overlay--leaving')
  ghost.inert = true
  ghost.setAttribute('aria-hidden', 'true')
  const originals = el.querySelectorAll('*')
  const copies = ghost.querySelectorAll('*')
  for (const copy of copies) copy.removeAttribute('id')
  document.body.append(ghost)
  copies.forEach((copy, index) => copyState(originals[index]!, copy))
  setTimeout(() => ghost.remove(), LEAVE_MS)
}

const states = new WeakMap<HTMLElement, BackdropState>()

export const vBackdropClose: Directive<HTMLElement, CloseHandler | undefined> = {
  mounted(el, binding) {
    const state: BackdropState = {
      handler: binding.value,
      pressedOnBackdrop: false,
      onPointerDown: (event) => {
        state.pressedOnBackdrop = event.target === el
      },
      onClick: (event) => {
        const shouldClose = state.pressedOnBackdrop && event.target === el
        state.pressedOnBackdrop = false
        if (shouldClose) state.handler?.()
      }
    }
    states.set(el, state)
    el.addEventListener('pointerdown', state.onPointerDown)
    el.addEventListener('click', state.onClick)
  },
  updated(el, binding) {
    const state = states.get(el)
    if (state) state.handler = binding.value
  },
  beforeUnmount(el) {
    playLeave(el)
    const state = states.get(el)
    if (!state) return
    el.removeEventListener('pointerdown', state.onPointerDown)
    el.removeEventListener('click', state.onClick)
    states.delete(el)
  }
}
