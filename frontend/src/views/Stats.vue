<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Download } from 'lucide-vue-next'
import { fetchStatistics, exportStatisticsCsv } from '../services/statistics'
import { errorMessage } from '../services/errors'
import { toast } from '../stores/ui'
import { today } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'

const from = ref(today().slice(0, 8) + '01'); const to = ref(today())
const data = ref<any>(null); const loading = ref(false); const error = ref('')

const DESC: Record<string, string> = {
  onTimeRate: '按时首次有效提交 ÷ 应报任务（含按时缺货申报）',
  currentRate: '已报（含补报）÷ 应报任务',
  alertRate: '触发 R1 ÷ 能完成 R1 比较（剔除缺货、无普通价、待补基准）',
  closeRate: '已办结 ÷ 已派发整改（待核查、已排除不入分母）',
}

async function load() {
  if (from.value > to.value) { error.value = '开始日期不能晚于结束日期'; return }
  loading.value = true; error.value = ''
  try { data.value = await fetchStatistics({ from: from.value, to: to.value }) }
  catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
async function exportCsv() {
  try { await exportStatisticsCsv({ from: from.value, to: to.value }) }
  catch (e) { toast(errorMessage(e, '导出失败'), 'err') }
}
onMounted(load)
</script>

<template>
  <div class="page-head">
    <div class="grow"><h1>报表统计</h1>
      <p class="sub">日报按业务日、工单按建单日期统计，区间含起止日（北京时间）。</p></div>
    <button class="btn" @click="exportCsv"><Download :size="15" />导出 CSV（含分子分母）</button>
  </div>

  <div class="filters">
    <div class="field"><label>开始日期</label><input v-model="from" type="date" class="input" @change="load" /></div>
    <div class="field"><label>结束日期</label><input v-model="to" type="date" class="input" @change="load" /></div>
  </div>

  <StateBlock v-if="loading" kind="loading" />
  <div v-else-if="error" class="card"><StateBlock kind="error" :desc="error" @retry="load" /></div>
  <div v-else-if="data" class="counts" style="grid-template-columns:repeat(auto-fit,minmax(220px,1fr))">
    <div v-for="m in data.metrics" :key="m.key" class="count-card">
      <div class="label">{{ m.label }}</div>
      <div class="value">{{ m.value ?? m.display ?? '暂无样本' }}</div>
      <div class="note">
        <template v-if="m.denominator > 0">{{ m.numerator }} / {{ m.denominator }}</template>
        <template v-else>分母为零，不计算比例</template>
      </div>
      <div class="note" style="margin-top:6px">{{ DESC[m.key] || '' }}</div>
    </div>
  </div>
</template>
