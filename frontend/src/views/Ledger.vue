<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { Download } from 'lucide-vue-next'
import { fetchLedger, fetchLedgerTrend, exportLedgerCsv } from '../services/ledger'
import { fetchSkus } from '../services/catalog'
import { errorMessage } from '../services/errors'
import { toast } from '../stores/ui'
import { today, fmtMoney, fmtPct } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'

const skus = ref<any[]>([]); const skuId = ref(''); const date = ref(today())
const data = ref<any>(null); const loading = ref(false); const error = ref('')
const trend = ref<{ date: string; price: number | null }[]>([])
const trendStore = ref('')

const comparable = computed(() => (data.value?.rows || []).filter((r: any) => r.price != null))
const excluded = computed(() => (data.value?.rows || []).filter((r: any) => r.price == null))

async function load() {
  if (!skuId.value) return
  loading.value = true; error.value = ''
  try {
    data.value = await fetchLedger({ skuId: skuId.value, date: date.value })
    if (!trendStore.value && comparable.value.length) trendStore.value = String(comparable.value[0].storeId)
    loadTrend()
  } catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
async function loadTrend() {
  if (!skuId.value || !trendStore.value) { trend.value = []; return }
  try { trend.value = await fetchLedgerTrend({ skuId: skuId.value, storeId: trendStore.value, days: 14 }) }
  catch { trend.value = [] }
}
async function exportCsv() {
  try { await exportLedgerCsv({ skuId: skuId.value, date: date.value }) }
  catch (e) { toast(errorMessage(e, '导出失败'), 'err') }
}
onMounted(async () => {
  try {
    skus.value = await fetchSkus()
    const water = skus.value.find((s) => s.spec?.includes('550')) || skus.value[0]
    if (water) { skuId.value = String(water.id); load() }
  } catch (e) { error.value = errorMessage(e, '商品加载失败') }
})

// SVG 趋势折线（缺失值断开）
const chart = computed(() => {
  const pts = trend.value
  const vals = pts.map((p) => p.price).filter((v): v is number => v != null)
  if (!pts.length || !vals.length) return null
  const W = 720, H = 220, padL = 52, padR = 16, padT = 18, padB = 34
  let min = Math.min(...vals), max = Math.max(...vals)
  if (min === max) { min -= 0.5; max += 0.5 }
  const span = max - min; min -= span * 0.15; max += span * 0.15
  const x = (i: number) => padL + (pts.length === 1 ? (W - padL - padR) / 2 : (i / (pts.length - 1)) * (W - padL - padR))
  const y = (v: number) => padT + (1 - (v - min) / (max - min)) * (H - padT - padB)
  const segments: string[] = []; let cur: string[] = []
  const dots: { cx: number; cy: number; label: string }[] = []
  pts.forEach((p, i) => {
    if (p.price == null) { if (cur.length) segments.push(cur.join(' ')); cur = [] }
    else {
      cur.push(`${x(i).toFixed(1)},${y(p.price).toFixed(1)}`)
      dots.push({ cx: x(i), cy: y(p.price), label: `${p.date} ${fmtMoney(p.price)}` })
    }
  })
  if (cur.length) segments.push(cur.join(' '))
  const ticks = [min + (max - min) * 0.15, (min + max) / 2, max - (max - min) * 0.15]
    .map((v) => ({ y: y(v), label: v.toFixed(2) }))
  const xLabels = pts.map((p, i) => ({ x: x(i), label: p.date.slice(5) }))
    .filter((_, i) => pts.length <= 8 || i % 2 === 0 || i === pts.length - 1)
  return { W, H, padL, segments, dots, ticks, xLabels }
})
</script>

<template>
  <div class="page-head">
    <div class="grow"><h1>价格台账</h1>
      <p class="sub">同 SKU 跨店对比当日最新有效报送的普通单件价。</p></div>
    <button class="btn" :disabled="!skuId" @click="exportCsv"><Download :size="15" />导出 CSV</button>
  </div>

  <div class="filters">
    <div class="field grow"><label>商品（SKU）</label>
      <select v-model="skuId" class="input" @change="trendStore = ''; load()">
        <option v-for="s in skus" :key="s.id" :value="s.id">{{ s.name }} · {{ s.brand }} {{ s.spec }} / {{ s.unit }}</option>
      </select></div>
    <div class="field"><label>日期</label><input v-model="date" type="date" class="input" @change="load" /></div>
  </div>

  <StateBlock v-if="loading" kind="loading" />
  <div v-else-if="error" class="card"><StateBlock kind="error" :desc="error" @retry="load" /></div>
  <template v-else-if="data">
    <div class="counts" style="grid-template-columns:repeat(auto-fit,minmax(200px,1fr))">
      <div class="count-card">
        <div class="label">跨店价差（最高 − 最低）</div>
        <div class="value" style="font-size:28px">{{ data.sampleEnough ? fmtMoney(data.priceDiff) : '样本不足' }}</div>
        <div class="note">{{ data.sampleEnough ? `可比门店 ${comparable.length} 家` : '可比门店少于两家，不计算价差' }}</div>
      </div>
      <div class="count-card">
        <div class="label">可比 / 单列原因</div>
        <div class="value" style="font-size:28px">{{ comparable.length }} / {{ excluded.length }}</div>
        <div class="note">缺货、未报、仅条件价单列原因</div>
      </div>
    </div>

    <div class="section">
      <div class="section-head"><h2>跨店对比 · {{ data.sku?.name }} {{ data.sku?.spec }}</h2>
        <span class="muted small">{{ data.date }}</span></div>
      <div class="table-wrap">
        <StateBlock v-if="!data.rows?.length" kind="empty" title="该日无台账数据"
          desc="可能是当日无报送任务，或你的范围不含相关门店。" />
        <table v-else>
          <thead><tr><th>门店</th><th class="right">普通单件价</th><th class="right">参考价</th><th class="right">偏离率</th><th>状态 / 原因</th></tr></thead>
          <tbody>
            <tr v-for="r in data.rows" :key="r.storeId">
              <td><div class="main-line">{{ r.storeName }}</div><div class="sub-line">{{ r.directionLabel }}</div></td>
              <td class="right num">{{ fmtMoney(r.price) }}</td>
              <td class="right num">{{ fmtMoney(r.referencePrice) }}</td>
              <td class="right num">{{ fmtPct(r.deviationRate) }}</td>
              <td>{{ r.statusLabel || '—' }}<span v-if="r.reason" class="muted"> · {{ r.reason }}</span></td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div class="section">
      <div class="section-head"><h2>近 14 天价格趋势</h2><div class="spacer" />
        <select v-model="trendStore" class="input" style="width:auto" @change="loadTrend">
          <option v-for="r in data.rows" :key="r.storeId" :value="r.storeId">{{ r.storeName }}</option>
        </select></div>
      <div class="card card-pad">
        <StateBlock v-if="!chart" kind="empty" title="暂无趋势数据" desc="该门店近 14 天没有可比报送价格。" />
        <svg v-else :viewBox="`0 0 ${chart.W} ${chart.H}`" style="width:100%;height:auto;display:block" role="img" aria-label="价格趋势折线图">
          <g v-for="tk in chart.ticks" :key="tk.label">
            <line :x1="chart.padL" :x2="chart.W - 16" :y1="tk.y" :y2="tk.y" stroke="var(--border)" stroke-width="1" />
            <text :x="chart.padL - 8" :y="tk.y + 4" text-anchor="end" font-size="11" fill="var(--muted)">{{ tk.label }}</text>
          </g>
          <polyline v-for="(seg, i) in chart.segments" :key="i" :points="seg" fill="none"
            stroke="var(--accent)" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" />
          <circle v-for="(d, i) in chart.dots" :key="i" :cx="d.cx" :cy="d.cy" r="3.5" fill="var(--surface)" stroke="var(--accent)" stroke-width="2">
            <title>{{ d.label }}</title>
          </circle>
          <text v-for="(l, i) in chart.xLabels" :key="i" :x="l.x" :y="chart.H - 10"
            text-anchor="middle" font-size="11" fill="var(--muted)">{{ l.label }}</text>
        </svg>
        <p class="muted small" style="margin:8px 0 0">缺货、未报或仅条件价的日期价格缺失，折线在该处断开。</p>
      </div>
    </div>
  </template>
</template>
