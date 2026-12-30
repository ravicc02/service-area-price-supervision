import { test, expect } from '@playwright/test'
import { randomUUID } from 'node:crypto'
import { apiAs, collectedAt, today, uploadPng } from './support'

// 业务流回归：只在隔离实例上运行（global-setup 已拦截产品端口），
// 数据基于演示种子：临江北向店 550mL 饮用水参考价 2.00、上浮 20%。

async function northWaterTask(ctx: any) {
  const res = await ctx.get(`/api/tasks?date=${today()}&page=1&size=100`)
  expect(res.ok()).toBeTruthy()
  const items = (await res.json()).items as any[]
  const task = items.find((t) => String(t.spec).includes('550mL') && !String(t.spec).includes('六瓶'))
  expect(task, 'seeded 550mL water task for store_north').toBeTruthy()
  return task
}

test('报送价偏高触发 R1，相同 requestId 幂等返回原结果', async () => {
  const store = await apiAs('store_north')
  try {
    const task = await northWaterTask(store.ctx)
    const attachmentId = await uploadPng(store.ctx)
    const payload = {
      taskId: task.id,
      requestId: randomUUID(),
      reportType: 'NORMAL',
      price: 2.6,
      collectedAt: collectedAt(),
      attachmentIds: [attachmentId],
      correctionReason: '回归测试更正报送',
    }
    const first = await store.ctx.post('/api/reports', { data: payload })
    expect(first.ok(), await first.text()).toBeTruthy()
    const result = await first.json()
    expect(result.judgement).toBe('R1_ALERT')
    expect(result.ticketId).toBeTruthy()

    const again = await store.ctx.post('/api/reports', { data: payload })
    expect(again.ok()).toBeTruthy()
    expect((await again.json()).reportId).toBe(result.reportId)
  } finally {
    await store.ctx.dispose()
  }
})

test('巡检标价与小票不一致触发 R2，工单派发→整改→办结', async () => {
  const inspector = await apiAs('inspector')
  const regulator = await apiAs('regulator')
  const store = await apiAs('store_north')
  try {
    const tree = await (await inspector.ctx.get('/api/org/tree')).json()
    const stores = tree.flatMap((r: any) => r.areas.flatMap((a: any) => a.stores))
    const north = stores.find((s: any) => s.name.includes('临江北向')) || stores[0]
    const skus = await (await inspector.ctx.get('/api/skus')).json()
    const water = skus.find((s: any) => String(s.spec).includes('550mL') && !String(s.spec).includes('六瓶'))
    expect(north && water).toBeTruthy()

    const created = await inspector.ctx.post('/api/inspections', {
      data: {
        requestId: randomUUID(),
        storeId: north.id,
        skuId: water.id,
        checkedAt: collectedAt(),
        shelfPrice: 2.5,
        conditionType: 'NORMAL',
        receiptPrice: 2.8,
        receiptQty: 1,
        receiptAt: collectedAt(),
        attachmentIds: [await uploadPng(inspector.ctx)],
      },
    })
    expect(created.ok(), await created.text()).toBeTruthy()
    const inspection = await created.json()
    expect(inspection.judgement).toBe('R2_ALERT')
    expect(inspection.ticketId).toBeTruthy()
    const ticketId = inspection.ticketId

    const act = async (ctx: any, data: any) => {
      const res = await ctx.post(`/api/tickets/${ticketId}/actions`, {
        data: { requestId: randomUUID(), attachmentIds: [], ...data },
      })
      expect(res.ok(), await res.text()).toBeTruthy()
      return res.json()
    }
    const dueAt = new Date(Date.now() + 48 * 3600 * 1000).toISOString().slice(0, 19)
    expect((await act(regulator.ctx, {
      action: 'DISPATCH', requirement: '将收银价修正为标价并上传新价签与小票', dueAt,
    })).status).toBe('PENDING_RECTIFY')

    expect((await act(store.ctx, {
      action: 'SUBMIT_RECTIFY',
      opinion: '已修正收银价为 2.50 元，附新价签与小票',
      attachmentIds: [await uploadPng(store.ctx)],
    })).status).toBe('PENDING_REVIEW')

    expect((await act(regulator.ctx, { action: 'APPROVE', opinion: '复核通过' })).status).toBe('CLOSED')

    const detail = await (await regulator.ctx.get(`/api/tickets/${ticketId}`)).json()
    expect(detail.status).toBe('CLOSED')
    expect(detail.flows.length).toBeGreaterThanOrEqual(3)
  } finally {
    await Promise.all([inspector.ctx.dispose(), regulator.ctx.dispose(), store.ctx.dispose()])
  }
})

test('补建当日任务幂等，台账/报表/导出可读', async () => {
  const regulator = await apiAs('regulator')
  try {
    const gen = async () => {
      const res = await regulator.ctx.post('/api/tasks/generate', { data: { date: today() } })
      expect(res.ok(), await res.text()).toBeTruthy()
      return res.json()
    }
    await gen()
    expect((await gen()).created).toBe(0)

    const skus = await (await regulator.ctx.get('/api/skus')).json()
    const water = skus.find((s: any) => String(s.spec).includes('550mL') && !String(s.spec).includes('六瓶'))
    const ledger = await regulator.ctx.get(`/api/ledger?skuId=${water.id}&date=${today()}`)
    expect(ledger.ok()).toBeTruthy()
    expect(Array.isArray((await ledger.json()).rows)).toBeTruthy()

    const stats = await regulator.ctx.get(`/api/statistics?from=${today().slice(0, 8)}01&to=${today()}`)
    expect(stats.ok()).toBeTruthy()
    const keys = (await stats.json()).metrics.map((m: any) => m.key)
    expect(keys).toEqual(expect.arrayContaining(['onTimeRate', 'currentRate', 'alertRate', 'closeRate']))

    const csv = await regulator.ctx.get(`/api/export/tasks.csv?date=${today()}`)
    expect(csv.ok()).toBeTruthy()
    expect((await csv.text()).length).toBeGreaterThan(0)
  } finally {
    await regulator.ctx.dispose()
  }
})
