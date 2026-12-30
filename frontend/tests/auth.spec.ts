import { test, expect, request } from '@playwright/test'
import { ACCOUNTS, apiAs, baseURL, loginAs } from './support'

test('未登录访问工作台被守卫到登录页', async ({ page }) => {
  await page.goto('/workbench')
  await expect(page).toHaveURL(/\/login$/)
  await expect(page.getByRole('heading', { name: '登录' })).toBeVisible()
})

test('密码错误停留在登录页并给出提示', async ({ page }) => {
  await page.goto('/login')
  await page.getByPlaceholder('请输入账号').fill('regulator')
  await page.getByPlaceholder('请输入密码').fill('wrong-password')
  await page.locator('form').getByRole('button', { name: '登录', exact: true }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  await expect(page).toHaveURL(/\/login$/)
  expect(await page.evaluate(() => localStorage.getItem('token'))).toBeNull()
})

test('监管员登录落工作台，退出后令牌失效', async ({ page }) => {
  await loginAs(page, 'regulator')
  await expect(page.getByRole('heading', { name: '工作台' })).toBeVisible()
  const token = await page.evaluate(() => localStorage.getItem('token'))
  expect(token).toBeTruthy()

  await page.getByRole('button', { name: '退出登录' }).click()
  await expect(page).toHaveURL(/\/login$/)
  expect(await page.evaluate(() => localStorage.getItem('token'))).toBeNull()

  const stale = await request.newContext({
    baseURL: baseURL(),
    extraHTTPHeaders: { Authorization: `Bearer ${token}` },
  })
  try {
    expect((await stale.get('/api/me')).status()).toBe(401)
  } finally {
    await stale.dispose()
  }
})

test('各角色登录落到各自首页', async ({ page }) => {
  for (const name of ['store_north', 'inspector', 'admin'] as const) {
    await loginAs(page, name)
    await page.evaluate(() => localStorage.removeItem('token'))
  }
})

test('无令牌与越权角色被接口拒绝', async () => {
  const anon = await request.newContext({ baseURL: baseURL() })
  try {
    expect((await anon.get('/api/me')).status()).toBe(401)
    expect((await anon.get('/api/workbench')).status()).toBe(401)
  } finally {
    await anon.dispose()
  }
  const store = await apiAs('store_north')
  try {
    // 账号管理仅 ADMIN
    expect((await store.ctx.get('/api/users')).status()).toBe(403)
    expect(ACCOUNTS.store_north.role).toBe('STORE')
  } finally {
    await store.ctx.dispose()
  }
})
