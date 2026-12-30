import { defineConfig } from '@playwright/test'

// 回归只跑隔离测试实例：TEST_BASE_URL 必须显式给出，且 global-setup 会拒绝产品/演示端口。
// 例：先以隔离库启动后端并托管构建产物（PORT=18081 ./run.sh），再
//   PRICE_SUPERVISION_TEST_ENV=isolated TEST_BASE_URL=http://127.0.0.1:18081 npm test
// 本机无 Playwright 自带浏览器时可用 PLAYWRIGHT_CHROMIUM_EXECUTABLE 指向已有的 chromium_headless_shell。
const executablePath = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE || undefined

export default defineConfig({
  testDir: 'tests',
  globalSetup: './tests/global-setup.ts',
  timeout: 120000,
  workers: 1,
  reporter: 'list',
  use: {
    baseURL: process.env.TEST_BASE_URL || 'http://127.0.0.1:18081',
    ...(executablePath ? { launchOptions: { executablePath } } : {}),
    ...(process.env.BROWSER_CHANNEL ? { channel: process.env.BROWSER_CHANNEL } : {}),
    actionTimeout: 10000,
    screenshot: 'only-on-failure',
  },
})
