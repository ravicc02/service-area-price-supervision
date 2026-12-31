// 接口层：严格按 docs/CONTRACT.md。统一错误 {code,message}，401 清令牌并跳登录。
// fetch 只允许出现在本层（scripts/check-architecture.mjs 校验）；页面与组件经 services 调用。
export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

const token = () => localStorage.getItem('token') || ''
const authHeaders = (): Record<string, string> => {
  const t = token()
  return t ? { Authorization: `Bearer ${t}` } : {}
}

function onUnauthorized(path: string) {
  if (path.startsWith('/auth/login')) return
  localStorage.removeItem('token')
  window.dispatchEvent(new Event('session-expired'))
  if (location.pathname !== '/login') location.href = '/login'
}

async function send(path: string, init: RequestInit, timeoutMs: number, failMessage: string): Promise<Response> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  let res: Response
  try {
    res = await fetch('/api' + path, { ...init, signal: controller.signal })
  } catch (e) {
    if (e instanceof DOMException && e.name === 'AbortError')
      throw new ApiError(0, '请求超时，请检查网络后重试')
    throw new ApiError(0, failMessage)
  } finally {
    clearTimeout(timer)
  }
  if (!res.ok) {
    let msg = `请求失败（${res.status}）`
    try {
      const j = await res.clone().json()
      if (j?.message) msg = j.message
    } catch { /* 保留默认文案 */ }
    if (res.status === 401) onUnauthorized(path)
    throw new ApiError(res.status, msg)
  }
  return res
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const res = await send(path, {
    method,
    headers: {
      ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
      ...authHeaders(),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  }, 45000, '无法连接服务器，请检查后端是否已启动（18080）')
  if (res.status === 204) return undefined as T
  const text = await res.text()
  if (!text) return undefined as T
  try {
    return JSON.parse(text) as T
  } catch {
    throw new ApiError(res.status, '服务暂不可用，请稍后重试')
  }
}

export const http = {
  get: <T>(p: string) => request<T>('GET', p),
  post: <T>(p: string, b?: unknown) => request<T>('POST', p, b ?? {}),
  put: <T>(p: string, b?: unknown) => request<T>('PUT', p, b ?? {}),
}

export async function upload<T>(path: string, file: File): Promise<T> {
  const fd = new FormData()
  fd.append('file', file)
  const res = await send(path, { method: 'POST', headers: authHeaders(), body: fd },
    60000, '上传失败：无法连接服务器')
  return res.json() as Promise<T>
}

/** 附件需带鉴权头，取 blob 后由调用方转 objectURL 展示。 */
export async function fetchBlob(path: string): Promise<Blob> {
  const res = await send(path, { headers: authHeaders() }, 45000, '附件加载失败：无法连接服务器')
  return res.blob()
}

/** CSV 等文件流导出：带鉴权下载并触发浏览器保存。 */
export async function downloadFile(path: string, filename: string) {
  const blob = await fetchBlob(path).catch((e: unknown) => {
    if (e instanceof ApiError && e.status === 0) throw new ApiError(0, '导出失败：无法连接服务器')
    throw e
  })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 4000)
}

export const qs = (o: Record<string, unknown>) => {
  const p = new URLSearchParams()
  for (const [k, v] of Object.entries(o)) if (v !== '' && v != null) p.set(k, String(v))
  const s = p.toString()
  return s ? '?' + s : ''
}
