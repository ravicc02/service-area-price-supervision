import { reactive } from 'vue'
import type { Notice, User } from '../types/domain'

export const getToken = () => localStorage.getItem('token') || ''
export function setToken(t: string) {
  if (t) localStorage.setItem('token', t)
  else localStorage.removeItem('token')
}

export const store = reactive({
  user: null as User | null,
  ready: false,
  notices: [] as Notice[],
  theme: (document.documentElement.dataset.theme || 'light') as 'light' | 'dark',
  toast: '' as string,
  toastKind: 'ok' as 'ok' | 'err',
})

export const unreadCount = () => store.notices.filter((n) => !n.read).length

window.addEventListener('session-expired', () => {
  store.user = null
  store.notices = []
})
