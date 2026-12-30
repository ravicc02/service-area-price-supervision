import { store } from './session'

let toastTimer: ReturnType<typeof setTimeout> | undefined
export function toast(msg: string, kind: 'ok' | 'err' = 'ok') {
  store.toast = msg
  store.toastKind = kind
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { store.toast = '' }, 3600)
}

export function toggleTheme() {
  store.theme = store.theme === 'dark' ? 'light' : 'dark'
  document.documentElement.dataset.theme = store.theme
  localStorage.setItem('theme', store.theme)
}
