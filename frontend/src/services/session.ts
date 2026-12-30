import { http } from '../api/http'
import { setToken, store } from '../stores/session'
import type { LoginResult, Notice, User } from '../types/domain'

export async function signIn(username: string, password: string): Promise<User> {
  const r = await http.post<LoginResult>('/auth/login', { username, password })
  setToken(r.token)
  store.user = r.user
  loadNotices()
  return r.user
}

export async function loadMe() {
  try { store.user = await http.get<User>('/me') } catch { store.user = null }
  store.ready = true
  if (store.user) loadNotices()
}

export async function loadNotices() {
  try { store.notices = await http.get<Notice[]>('/notifications') } catch { /* 静默 */ }
}

export async function markRead(n: Notice) {
  if (n.read) return
  n.read = true // 乐观更新，失败回滚
  try { await http.post(`/notifications/${n.id}/read`) }
  catch { n.read = false }
}

export async function logout() {
  try { await http.post('/auth/logout') } catch { /* 忽略 */ }
  setToken('')
  store.user = null
  store.notices = []
}

export async function changePassword(oldPassword: string, newPassword: string) {
  await http.post('/auth/change-password', { oldPassword, newPassword })
  if (store.user) store.user.mustChangePassword = false
}
