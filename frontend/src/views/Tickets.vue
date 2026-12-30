<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { fetchTickets } from '../services/tickets'
import { errorMessage } from '../services/errors'
import { TICKET_STATUS } from '../config/labels'
import { fmtMoney, fmtPct, fmtTime, toneOf } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'

const router = useRouter()
const status = ref(''); const ruleType = ref(''); const overdue = ref('')
const items = ref<any[]>([]); const total = ref(0); const page = ref(1); const size = 20
const loading = ref(true); const error = ref('')

async function load() {
  loading.value = true; error.value = ''
  try {
    const r = await fetchTickets({
      status: status.value, ruleType: ruleType.value,
      overdue: overdue.value === '' ? '' : overdue.value === 'true', page: page.value, size,
    })
    items.value = r.items || []; total.value = r.total ?? items.value.length
  } catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
function search() { page.value = 1; load() }
onMounted(load)
</script>

<template>
  <div class="page-head">
    <div class="grow"><h1>工单</h1>
      <p class="sub">R1 报送价偏高与 R2 标价结算不一致分开核查，各自保留结论。共 {{ total }} 张。</p></div>
  </div>

  <div class="filters">
    <div class="field"><label>状态</label>
      <select v-model="status" class="input" @change="search">
        <option value="">全部状态</option>
        <option v-for="(v, k) in TICKET_STATUS" :key="k" :value="k">{{ v }}</option>
      </select></div>
    <div class="field"><label>规则</label>
      <select v-model="ruleType" class="input" @change="search">
        <option value="">全部规则</option>
        <option value="R1">R1 报送价偏高</option>
        <option value="R2">R2 标价与结算不一致</option>
      </select></div>
    <div class="field"><label>逾期</label>
      <select v-model="overdue" class="input" @change="search">
        <option value="">全部</option><option value="true">仅已逾期</option><option value="false">未逾期</option>
      </select></div>
  </div>

  <div class="table-wrap">
    <StateBlock v-if="loading" kind="loading" />
    <StateBlock v-else-if="error" kind="error" :desc="error" @retry="load" />
    <StateBlock v-else-if="!items.length" kind="empty" title="没有符合条件的工单"
      desc="预警命中后自动建单；若刚提交报送或巡检，可稍后刷新。" />
    <table v-else>
      <thead><tr><th>工单</th><th>门店 / 商品</th><th>问题</th><th>状态</th><th>责任人</th><th>整改期限</th></tr></thead>
      <tbody>
        <tr v-for="t in items" :key="t.id" class="clickable" :class="{ 'overdue-row': t.overdue }"
          @click="router.push(`/tickets/${t.id}`)">
          <td><span class="tag" :class="t.ruleType === 'R1' ? 'r1' : 'r2'">{{ t.ruleType }}</span>
            <div class="sub-line">#{{ t.id }} · {{ fmtTime(t.createdAt) }}</div></td>
          <td><div class="main-line">{{ t.storeName }}</div>
            <div class="sub-line">{{ t.skuName }} {{ t.spec }} / {{ t.unit }}</div></td>
          <td>{{ t.summary }}
            <div class="sub-line">
              <template v-if="t.deviationRate != null">偏离 {{ fmtPct(t.deviationRate) }}</template>
              <template v-if="t.diffAmount != null">差额 {{ fmtMoney(Math.abs(t.diffAmount)) }}</template>
            </div></td>
          <td><span class="status" :class="toneOf(t.status)">{{ t.statusLabel || TICKET_STATUS[t.status] }}</span>
            <div v-if="t.overdue" class="sub-line" style="color:var(--danger);font-weight:600">已逾期</div></td>
          <td>{{ t.assigneeName || '—' }}</td>
          <td class="num">{{ fmtTime(t.dueAt) }}</td>
        </tr>
      </tbody>
    </table>
  </div>
  <div v-if="total > size" class="pager">
    <span>第 {{ page }} / {{ Math.ceil(total / size) }} 页</span>
    <button class="btn sm" :disabled="page <= 1" @click="page--; load()">上一页</button>
    <button class="btn sm" :disabled="page * size >= total" @click="page++; load()">下一页</button>
  </div>
</template>
