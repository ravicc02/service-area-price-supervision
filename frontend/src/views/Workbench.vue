<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { Download, RefreshCw } from 'lucide-vue-next'
import { fetchWorkbench, generateTasks, exportTasksCsv } from '../services/workbench'
import { fetchOrgTree } from '../services/catalog'
import { errorMessage } from '../services/errors'
import { store } from '../stores/session'
import { toast } from '../stores/ui'
import { TASK_STATUS, TICKET_STATUS } from '../config/labels'
import { today, fmtMoney, fmtTime, toneOf } from '../utils/format'
import type { OrgRegion } from '../types/domain'
import StateBlock from '../components/StateBlock.vue'

const router = useRouter()
const date = ref(today()); const regionId = ref(''); const direction = ref('')
const regions = ref<OrgRegion[]>([])
const data = ref<any>(null); const loading = ref(true); const error = ref('')
const tab = ref<'missing' | 'pendingBase' | 'pendingCheck' | 'overdue'>('missing')
const genBusy = ref(false)

const cards = computed(() => {
  const c = data.value?.counts || {}
  return [
    { key: 'missing' as const, label: '漏报', value: c.missing ?? 0, cls: (c.missing ?? 0) > 0 ? 'alert' : '', note: '逾期未报送的任务' },
    { key: 'pendingBase' as const, label: '待补基准', value: c.pendingBase ?? 0, cls: (c.pendingBase ?? 0) > 0 ? 'warn' : '', note: '缺参考价，无法判定' },
    { key: 'pendingCheck' as const, label: '待核查工单', value: c.pendingCheck ?? 0, cls: (c.pendingCheck ?? 0) > 0 ? 'warn' : '', note: '预警已生成，待确认' },
    { key: 'overdue' as const, label: '逾期整改', value: c.overdue ?? 0, cls: (c.overdue ?? 0) > 0 ? 'alert' : '', note: '已过整改期限' },
  ]
})
const emptyDesc: Record<string, string> = {
  missing: '该日期与范围内没有漏报任务。若当日尚未生成任务，可点右上角补建。',
  pendingBase: '没有因缺少参考价而无法判定的报送。',
  pendingCheck: '没有待核查的预警工单。',
  overdue: '没有逾期的整改工单。',
}

async function load() {
  loading.value = true; error.value = ''
  try {
    data.value = await fetchWorkbench({ date: date.value, regionId: regionId.value, direction: direction.value })
  } catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
async function generate() {
  genBusy.value = true
  try {
    const r = await generateTasks(date.value)
    toast(`任务补建完成：新增 ${r.created} 条，共 ${r.total} 条`); load()
  } catch (e) { toast(errorMessage(e, '补建失败'), 'err') }
  finally { genBusy.value = false }
}
async function exportTasks() {
  try { await exportTasksCsv(date.value) }
  catch (e) { toast(errorMessage(e, '导出失败'), 'err') }
}
onMounted(async () => {
  try { regions.value = await fetchOrgTree() } catch { /* 下拉为空不阻塞 */ }
  load()
})
</script>

<template>
  <div class="page-head">
    <div class="grow">
      <h1>工作台</h1>
      <p class="sub">
        {{ date }} · 应报 {{ data?.counts?.todayTasks ?? '—' }} 项，已报 {{ data?.counts?.todayReported ?? '—' }} 项
        <template v-if="data?.counts"> · 待整改 {{ data.counts.pendingRectify ?? 0 }} · 待复核 {{ data.counts.pendingReview ?? 0 }}</template>
      </p>
    </div>
    <button class="btn" @click="exportTasks"><Download :size="15" />导出当日任务</button>
    <button class="btn" :disabled="genBusy" @click="generate"><RefreshCw :size="15" />{{ genBusy ? '补建中…' : '补建当日任务' }}</button>
  </div>

  <div class="filters">
    <div class="field"><label>业务日期</label><input v-model="date" type="date" class="input" @change="load" /></div>
    <div class="field"><label>片区</label>
      <select v-model="regionId" class="input" @change="load">
        <option value="">全部片区</option>
        <option v-for="r in regions" :key="r.id" :value="r.id">{{ r.name }}</option>
      </select></div>
    <div class="field"><label>方向</label>
      <select v-model="direction" class="input" @change="load">
        <option value="">全部方向</option><option value="NORTH">北向</option>
        <option value="SOUTH">南向</option><option value="EAST">东向</option><option value="WEST">西向</option>
      </select></div>
  </div>

  <StateBlock v-if="loading" kind="loading" />
  <div v-else-if="error" class="card"><StateBlock kind="error" :desc="error" @retry="load" /></div>
  <template v-else>
    <div v-if="data?.counts?.todayTasks === 0" class="banner">
      该日期下尚无报送任务。可能是监管清单未覆盖当日，或任务尚未生成——可点「补建当日任务」按清单补建。
    </div>
    <div class="counts">
      <button v-for="c in cards" :key="c.key" class="count-card" :class="[c.cls, { selected: tab === c.key }]"
        @click="tab = c.key">
        <div class="label">{{ c.label }}</div>
        <div class="value">{{ c.value }}</div>
        <div class="note">{{ c.note }}</div>
      </button>
    </div>

    <div class="section">
      <div class="section-head"><h2>{{ cards.find((c) => c.key === tab)?.label }}明细</h2>
        <span class="muted small">共 {{ (data?.[tab] || []).length }} 条</span></div>

      <!-- 任务类明细：漏报 / 待补基准 -->
      <div v-if="tab === 'missing' || tab === 'pendingBase'" class="table-wrap">
        <StateBlock v-if="!(data?.[tab] || []).length" kind="empty" title="无此项" :desc="emptyDesc[tab]" />
        <table v-else>
          <thead><tr><th>门店</th><th>商品</th><th>状态</th><th>截止</th><th class="right">报送价</th><th></th></tr></thead>
          <tbody>
            <tr v-for="t in data[tab]" :key="t.id">
              <td><div class="main-line">{{ t.storeName }}</div>
                <div class="sub-line">{{ t.areaName }} · {{ t.directionLabel }}</div></td>
              <td><div class="main-line">{{ t.skuName }}</div>
                <div class="sub-line">{{ t.brand }} {{ t.spec }} / {{ t.unit }} · {{ t.skuCode }}</div></td>
              <td><span class="status" :class="toneOf(t.status)">{{ t.statusLabel || TASK_STATUS[t.status] || t.status }}</span>
                <div v-if="t.judgementLabel" class="sub-line">{{ t.judgementLabel }}</div></td>
              <td class="num">{{ fmtTime(t.deadline) }}</td>
              <td class="right num">{{ fmtMoney(t.lastPrice) }}</td>
              <td class="right"><button class="btn sm ghost" @click="router.push('/tasks')">去处理</button></td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 工单类明细：待核查 / 逾期 -->
      <div v-else class="table-wrap">
        <StateBlock v-if="!(data?.[tab] || []).length" kind="empty" title="无此项" :desc="emptyDesc[tab]" />
        <table v-else>
          <thead><tr><th>工单</th><th>门店 / 商品</th><th>问题</th><th>状态</th><th>期限</th></tr></thead>
          <tbody>
            <tr v-for="t in data[tab]" :key="t.id" class="clickable" :class="{ 'overdue-row': t.overdue }"
              @click="router.push(`/tickets/${t.id}`)">
              <td><span class="tag" :class="t.ruleType === 'R1' ? 'r1' : 'r2'">{{ t.ruleType }}</span>
                <div class="sub-line">#{{ t.id }}</div></td>
              <td><div class="main-line">{{ t.storeName }}</div>
                <div class="sub-line">{{ t.skuName }} {{ t.spec }}</div></td>
              <td>{{ t.summary }}</td>
              <td><span class="status" :class="toneOf(t.status)">{{ t.statusLabel || TICKET_STATUS[t.status] }}</span>
                <div v-if="t.overdue" class="sub-line" style="color:var(--danger);font-weight:600">已逾期</div></td>
              <td class="num">{{ fmtTime(t.dueAt) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </template>

</template>
