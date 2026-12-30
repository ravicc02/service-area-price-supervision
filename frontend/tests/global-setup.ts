import { request, type FullConfig } from '@playwright/test'
import { ACCOUNTS, baseURL, today } from './support'

// 拒绝向产品/演示实例写数据：flows 会真实报送、巡检并流转工单，
// 因此必须显式声明隔离环境，且 baseURL 不得落在产品/演示/开发代理端口上。
const PRODUCT_PORTS = new Set(['8080', '5173', '18080'])

export default async function globalSetup(_config: FullConfig) {
  if (process.env.PRICE_SUPERVISION_TEST_ENV !== 'isolated') {
    throw new Error(
      'Refusing to run: set PRICE_SUPERVISION_TEST_ENV=isolated and point TEST_BASE_URL ' +
      'at a disposable test instance (fresh database), never the product/demo service.',
    )
  }
  if (!process.env.TEST_BASE_URL) {
    throw new Error('Refusing to run: TEST_BASE_URL must be set explicitly, e.g. http://127.0.0.1:18081')
  }
  const target = new URL(baseURL())
  if (!['127.0.0.1', 'localhost'].includes(target.hostname) || !target.port || PRODUCT_PORTS.has(target.port)) {
    throw new Error(
      `Refusing to run against ${target.origin}: regression requires an isolated localhost ` +
      'instance on a non-product port (not 8080/5173/18080).',
    )
  }

  // 只读核对隔离实例已启动且演示种子齐全（登录仅签发令牌，不写业务数据）。
  const anon = await request.newContext({ baseURL: baseURL() })
  try {
    const login = await anon.post('/api/auth/login', {
      data: { username: 'regulator', password: ACCOUNTS.regulator.password },
    }).catch(() => null)
    if (!login) {
      throw new Error(
        `Isolated instance at ${target.origin} is not reachable. Start the backend there ` +
        'with a fresh database (it also serves the built frontend), then rerun.',
      )
    }
    if (!login.ok()) {
      throw new Error(
        `Isolated instance at ${target.origin} did not accept the regulator demo account ` +
        `(${login.status()}). Start it with a fresh database so the demo seed is created, ` +
        'and make sure it serves the built frontend (npm run build first).',
      )
    }
    const { token } = await login.json()
    const api = await request.newContext({
      baseURL: baseURL(),
      extraHTTPHeaders: { Authorization: `Bearer ${token}` },
    })
    try {
      const wb = await api.get(`/api/workbench?date=${today()}`)
      if (!wb.ok() || !(await wb.json()).counts) {
        throw new Error(`Isolated instance workbench check failed (${wb.status()}); seed data may be missing.`)
      }
      const tickets = await api.get('/api/tickets?page=1&size=5')
      if (!tickets.ok()) throw new Error(`Isolated instance tickets check failed (${tickets.status()}).`)
    } finally {
      await api.dispose()
    }
  } finally {
    await anon.dispose()
  }
}
