# 前端（Vue 3 + Vite + TypeScript）

服务区超市商品价格监管系统前端。接口按上级目录 `CONTRACT.md` 对接，开发时 `/api` 代理到 `http://localhost:18080`。

```bash
npm install
npm run dev                  # http://localhost:5173
npm run check:architecture   # 分层依赖校验
npm run build                # vue-tsc 类型检查 + 构建到 dist/
```

## 分层

```
src/
  api/http.ts        统一请求/超时/401/附件与 CSV 下载，fetch 只允许在本层
  services/          业务动作编排（session/workbench/tasks/inspections/tickets/admin/ledger/statistics/catalog/attachments/errors）
  stores/            session（用户/通知/令牌）与 ui（toast/主题）
  router/index.ts    路由与角色守卫（导航定义在 config/navigation.ts）
  types/domain.ts    领域类型
  config/            navigation（导航/角色首页/演示账号）、labels（枚举中文映射）
  utils/             format（日期/金额/状态色点）、id（幂等 requestId）
  views/ components/ 页面与组件，只调用 services/stores，不直连 http
scripts/check-architecture.mjs  依赖方向、fetch 位置、直连 http、循环导入校验
tests/               Playwright 回归（auth/pages/flows + global-setup）
```

## Playwright 回归

只对隔离实例运行，拒绝向产品/演示端口写数据：

```bash
npm run build
# 另开终端以隔离库启动后端并托管构建产物（非产品端口），例如在项目根：PORT=18081 ./run.sh
PRICE_SUPERVISION_TEST_ENV=isolated TEST_BASE_URL=http://127.0.0.1:18081 npm test
```

`global-setup` 要求显式声明隔离环境与 `TEST_BASE_URL`，且端口不得为 8080/5173/18080；未声明、指向产品端口或实例不可达时直接拒绝运行。无 Playwright 自带浏览器时可用 `PLAYWRIGHT_CHROMIUM_EXECUTABLE` 指向已有的 chromium_headless_shell。

演示账号见登录页（点击填充）。深浅色跟随系统，可在顶栏手动切换。
