import { expect, request, type APIRequestContext, type Page } from '@playwright/test'

export const baseURL = () => process.env.TEST_BASE_URL || 'http://127.0.0.1:18081'

export const ACCOUNTS = {
  admin: { password: process.env.TEST_ADMIN_PASSWORD || 'Admin@123', role: 'ADMIN', home: '/workbench' },
  regulator: { password: process.env.TEST_DEMO_PASSWORD || 'Demo@123', role: 'REGULATOR', home: '/workbench' },
  regulator2: { password: process.env.TEST_DEMO_PASSWORD || 'Demo@123', role: 'REGULATOR', home: '/workbench' },
  store_north: { password: process.env.TEST_DEMO_PASSWORD || 'Demo@123', role: 'STORE', home: '/tasks' },
  store_south: { password: process.env.TEST_DEMO_PASSWORD || 'Demo@123', role: 'STORE', home: '/tasks' },
  inspector: { password: process.env.TEST_DEMO_PASSWORD || 'Demo@123', role: 'INSPECTOR', home: '/inspections' },
} as const
export type AccountName = keyof typeof ACCOUNTS

export const today = () => {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

/** 业务日内不晚于当前、且不晚于报送截止（默认 10:00）的采集时间。 */
export const collectedAt = () => {
  const now = new Date()
  const cap = new Date(now)
  cap.setHours(9, 59, 0, 0)
  const t = now < cap ? new Date(now.getTime() - 60000) : cap
  const p = (n: number) => String(n).padStart(2, '0')
  return `${today()}T${p(t.getHours())}:${p(t.getMinutes())}:00`
}

export async function loginAs(page: Page, name: AccountName) {
  await page.goto('/login')
  await page.getByPlaceholder('请输入账号').fill(name)
  await page.getByPlaceholder('请输入密码').fill(ACCOUNTS[name].password)
  await page.locator('form').getByRole('button', { name: '登录', exact: true }).click()
  await expect(page).toHaveURL(new RegExp(ACCOUNTS[name].home + '$'))
  expect(await page.evaluate(() => localStorage.getItem('token'))).toBeTruthy()
}

export async function apiAs(name: AccountName): Promise<{ ctx: APIRequestContext; token: string; user: any }> {
  const anon = await request.newContext({ baseURL: baseURL() })
  try {
    const res = await anon.post('/api/auth/login', {
      data: { username: name, password: ACCOUNTS[name].password },
    })
    expect(res.ok(), `login ${name}: ${res.status()}`).toBeTruthy()
    const { token, user } = await res.json()
    expect(user.role).toBe(ACCOUNTS[name].role)
    const ctx = await request.newContext({
      baseURL: baseURL(),
      extraHTTPHeaders: { Authorization: `Bearer ${token}` },
    })
    return { ctx, token, user }
  } finally {
    await anon.dispose()
  }
}

/** 1x1 PNG，作为价签/小票凭证附件。 */
export const PNG_1PX = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII=',
  'base64',
)

export async function uploadPng(ctx: APIRequestContext): Promise<number> {
  const res = await ctx.post('/api/attachments', {
    multipart: { file: { name: 'evidence.png', mimeType: 'image/png', buffer: PNG_1PX } },
  })
  expect(res.ok(), `upload attachment: ${res.status()} ${await res.text()}`).toBeTruthy()
  return (await res.json()).id
}
