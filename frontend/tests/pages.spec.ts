import { test, expect, type Page } from '@playwright/test'
import { loginAs, type AccountName } from './support'

const REGULATOR_PAGES: [string, string][] = [
  ['/workbench', '工作台'],
  ['/tasks', '今日报送'],
  ['/inspections', '现场巡检'],
  ['/tickets', '工单'],
  ['/admin', '规则与档案'],
  ['/ledger', '价格台账'],
  ['/stats', '报表统计'],
]

async function visitAll(page: Page, pages: [string, string][], width: number) {
  await page.setViewportSize({ width, height: 900 })
  for (const [path, heading] of pages) {
    await page.goto(path)
    await expect(page.getByRole('heading', { name: heading, exact: true }), path).toBeVisible()
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    )
    expect(overflow, `${path} @${width}px horizontal overflow`).toBeLessThanOrEqual(1)
  }
}

test('监管员全部页面桌面与移动宽度可达且无横向溢出', async ({ page }) => {
  const errors: string[] = []
  page.on('pageerror', (e) => errors.push(String(e)))
  await loginAs(page, 'regulator')
  await visitAll(page, REGULATOR_PAGES, 1440)
  await visitAll(page, REGULATOR_PAGES, 390)
  expect(errors).toEqual([])
})

test('门店与巡检员只看到本角色页面，越界路由回首页', async ({ page }) => {
  const cases: { name: AccountName; pages: [string, string][]; forbidden: string; home: string }[] = [
    {
      name: 'store_north',
      pages: [['/tasks', '今日报送'], ['/tickets', '工单'], ['/ledger', '价格台账'], ['/stats', '报表统计']],
      forbidden: '/workbench',
      home: '/tasks',
    },
    {
      name: 'inspector',
      pages: [['/inspections', '现场巡检'], ['/tickets', '工单']],
      forbidden: '/ledger',
      home: '/inspections',
    },
  ]
  for (const c of cases) {
    await loginAs(page, c.name)
    await visitAll(page, c.pages, 1440)
    await page.goto(c.forbidden)
    await expect(page).toHaveURL(new RegExp(c.home + '$'))
    await page.evaluate(() => localStorage.removeItem('token'))
  }
})

test('工单列表可进入详情', async ({ page }) => {
  await loginAs(page, 'regulator')
  await page.goto('/tickets')
  const firstRow = page.locator('tbody tr.clickable').first()
  await expect(firstRow).toBeVisible()
  await firstRow.click()
  await expect(page).toHaveURL(/\/tickets\/\d+$/)
  await expect(page.locator('main')).toContainText('工单')
})

test('深浅色切换生效', async ({ page }) => {
  await loginAs(page, 'regulator')
  const before = await page.evaluate(() => document.documentElement.dataset.theme)
  await page.getByRole('button', { name: /切换(深色|浅色)/ }).first().click()
  const after = await page.evaluate(() => document.documentElement.dataset.theme)
  expect(after).not.toBe(before)
  expect(['light', 'dark']).toContain(after)
})
