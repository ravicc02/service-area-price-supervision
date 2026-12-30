// 前端分层校验（做法复用研舟研究生管理系统 scripts/check-architecture.mjs 并按本项目适配）：
// 依赖方向 types → config → api/utils → stores → router/services → views/components；
// fetch 只允许在 api 层；views/components/App 不直连 http；services 不依赖 views/components/router。
import fs from 'node:fs'
import path from 'node:path'
import ts from 'typescript'
import assert from 'node:assert/strict'

const root = path.resolve(import.meta.dirname, '../src')
const files = []
function walk(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const file = path.join(dir, entry.name)
    if (entry.isDirectory()) walk(file)
    else if (/\.(ts|vue)$/.test(file)) files.push(file)
  }
}
walk(root)

const relative = (file) => path.relative(root, file).split(path.sep).join('/')
const layer = (file) => {
  const rel = relative(file)
  return rel.includes('/') ? rel.split('/')[0] : 'root' // App.vue / main.ts
}
// 每层允许依赖的层（root 为应用壳：可组装 router/services/stores/views，但不直连 api）
const allowed = {
  types: new Set(['types']),
  config: new Set(['types', 'config']),
  api: new Set(['api', 'types', 'config']),
  utils: new Set(['utils', 'types', 'config']),
  stores: new Set(['stores', 'types', 'config', 'utils']),
  router: new Set(['router', 'stores', 'config', 'types', 'views']),
  services: new Set(['services', 'api', 'stores', 'types', 'config', 'utils']),
  components: new Set(['components', 'services', 'stores', 'types', 'config', 'utils']),
  views: new Set(['views', 'components', 'services', 'stores', 'types', 'config', 'utils']),
  root: new Set(['root', 'router', 'services', 'stores', 'types', 'config', 'utils', 'views', 'components']),
}

const graph = new Map()
const violations = []

// demo 扁平结构不得回潮
for (const flat of ['api.ts', 'store.ts', 'router.ts', 'utils.ts']) {
  if (fs.existsSync(path.join(root, flat)))
    violations.push(`src/${flat} is the old flat layout; move it into its layer directory`)
}

for (const file of files) {
  const text = fs.readFileSync(file, 'utf8')
  const script = file.endsWith('.vue')
    ? text.match(/<script[^>]*>([\s\S]*?)<\/script>/)?.[1] || ''
    : text
  const source = ts.createSourceFile(file, script, ts.ScriptTarget.Latest, true)
  const refs = []
  const visit = (node) => {
    if (ts.isImportDeclaration(node) && ts.isStringLiteral(node.moduleSpecifier))
      refs.push(node.moduleSpecifier.text)
    // 路由懒加载等动态 import() 同样计入依赖图
    if (ts.isCallExpression(node) && node.expression.kind === ts.SyntaxKind.ImportKeyword
        && node.arguments.length && ts.isStringLiteral(node.arguments[0]))
      refs.push(node.arguments[0].text)
    ts.forEachChild(node, visit)
  }
  visit(source)

  const edges = []
  for (const ref of refs) {
    if (!ref.startsWith('.')) continue
    const target = path.resolve(path.dirname(file), ref)
    const resolved = [target, target + '.ts', target + '.vue', path.join(target, 'index.ts')]
      .find((p) => fs.existsSync(p) && fs.statSync(p).isFile())
    if (!resolved) {
      violations.push(`${relative(file)} imports missing ${ref}`)
      continue
    }
    edges.push(resolved)
    if (allowed[layer(file)] && !allowed[layer(file)].has(layer(resolved)))
      violations.push(`${relative(file)} (${layer(file)}) must not import ${relative(resolved)} (${layer(resolved)})`)
  }
  graph.set(file, edges)

  if (layer(file) !== 'api' && /\bfetch\s*\(/.test(script))
    violations.push(`${relative(file)} performs transport outside api/http.ts`)
  if (layer(file) !== 'api' && /\b(XMLHttpRequest|WebSocket)\b/.test(script))
    violations.push(`${relative(file)} opens transport outside api/http.ts`)
  if (['views', 'components', 'root'].includes(layer(file)) && /\bhttp\s*\./.test(script))
    violations.push(`${relative(file)} calls the HTTP client directly; move requests into services`)
}

const active = new Set(), done = new Set()
function checkCycles(file, stack = []) {
  if (active.has(file)) {
    violations.push('Import cycle: ' + [...stack, file].map(relative).join(' -> '))
    return
  }
  if (done.has(file)) return
  active.add(file)
  for (const next of graph.get(file) || []) checkCycles(next, [...stack, file])
  active.delete(file)
  done.add(file)
}
for (const file of files) checkCycles(file)

assert.deepEqual(violations, [], violations.join('\n'))
console.log(`Frontend architecture verified across ${files.length} source files. Layer directions and import graph passed.`)
