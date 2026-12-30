<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { Search, X } from 'lucide-vue-next'
import { fetchTasks, fetchTask, submitReport, submitFeedback as submitFeedbackRequest } from '../services/tasks'
import { errorMessage } from '../services/errors'
import { store } from '../stores/session'
import { toast } from '../stores/ui'
import { TASK_STATUS, JUDGEMENT, REPORT_TYPE } from '../config/labels'
import { today, nowLocal, fmtMoney, fmtPct, fmtTime, toneOf, validPrice } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'
import PhotoUpload from '../components/PhotoUpload.vue'
import AttachmentImg from '../components/AttachmentImg.vue'

const router = useRouter()
const date = ref(today()); const status = ref(''); const keyword = ref('')
const items = ref<any[]>([]); const total = ref(0); const page = ref(1); const size = 20
const loading = ref(true); const error = ref('')
const isStore = computed(() => store.user?.role === 'STORE')

async function load() {
  loading.value = true; error.value = ''
  try {
    const r = await fetchTasks({ date: date.value, status: status.value, keyword: keyword.value, page: page.value, size })
    items.value = r.items || []; total.value = r.total ?? items.value.length
  } catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
function search() { page.value = 1; load() }
onMounted(load)

// ---- 报送表单 ----
const task = ref<any>(null)
const step = ref<'form' | 'summary' | 'result'>('form')
const result = ref<any>(null)
const busy = ref(false); const formErr = ref('')
const form = ref<any>({})
function openReport(t: any, correction = false) {
  task.value = t; step.value = 'form'; result.value = null; formErr.value = ''
  form.value = {
    reportType: 'NORMAL', price: '', promoPrice: '', promoCondition: '', promoValidTo: '',
    stockReason: '', collectedAt: nowLocal(), attachmentIds: [] as number[],
    correctionReason: '', lateReason: '', isCorrection: correction,
  }
}
const needPrice = computed(() => ['NORMAL', 'PROMO'].includes(form.value.reportType))
const needPromo = computed(() => ['PROMO', 'CONDITION_ONLY'].includes(form.value.reportType))
const isLate = computed(() => task.value && new Date() > new Date(task.value.deadline) && !task.value.firstSubmittedAt)

function validate(): string {
  const f = form.value
  if (needPrice.value && !validPrice(f.price)) return '请填写普通单件价（大于 0，最多两位小数）'
  if (needPromo.value && !validPrice(f.promoPrice)) return '请填写优惠价（大于 0，最多两位小数）'
  if (needPromo.value && !f.promoCondition.trim()) return '请填写优惠适用条件（如：会员专享）'
  if (needPromo.value && !f.promoValidTo) return '请填写优惠有效期至'
  if (f.reportType === 'OUT_OF_STOCK' && !f.stockReason.trim()) return '请填写缺货原因'
  if (!f.collectedAt) return '请填写采集时间'
  if (new Date(f.collectedAt) > new Date()) return '采集时间不能晚于当前时间'
  if (!f.collectedAt.startsWith(task.value.bizDate)) return '采集时间须在业务日内'
  if (!f.attachmentIds.length) return '请上传价签照片（缺货时上传货架照片）'
  if (f.isCorrection && !f.correctionReason.trim()) return '更正须填写原因'
  if (isLate.value && !f.lateReason.trim()) return '补报须注明原因'
  return ''
}
function toSummary() { formErr.value = validate(); if (!formErr.value) step.value = 'summary' }

async function submit() {
  busy.value = true; formErr.value = ''
  const f = form.value
  const reasons = [f.correctionReason, isLate.value ? `补报原因：${f.lateReason}` : ''].filter(Boolean).join('；')
  try {
    result.value = await submitReport({
      taskId: task.value.id, reportType: f.reportType,
      price: needPrice.value ? Number(f.price) : null,
      promoPrice: needPromo.value ? Number(f.promoPrice) : null,
      promoCondition: needPromo.value ? f.promoCondition.trim() : null,
      promoValidTo: needPromo.value ? f.promoValidTo : null,
      stockReason: f.reportType === 'OUT_OF_STOCK' ? f.stockReason.trim() : null,
      collectedAt: f.collectedAt.length === 16 ? f.collectedAt + ':00' : f.collectedAt,
      attachmentIds: f.attachmentIds,
      correctionReason: reasons || null,
    })
    step.value = 'result'; load()
  } catch (e) { formErr.value = errorMessage(e, '提交失败，表单已保留，可重试') }
  finally { busy.value = false }
}

// ---- 档案问题反馈 ----
const fbTask = ref<any>(null); const fb = ref({ actualSpec: '', note: '' }); const fbBusy = ref(false)
async function submitFeedback() {
  if (!fb.value.actualSpec.trim()) { toast('请填写实物规格', 'err'); return }
  fbBusy.value = true
  try {
    await submitFeedbackRequest(fbTask.value.id, { actualSpec: fb.value.actualSpec.trim(), note: fb.value.note.trim() })
    toast('档案问题已反馈，监管员核对后调整后续清单'); fbTask.value = null
  } catch (e) { toast(errorMessage(e, '反馈失败'), 'err') }
  finally { fbBusy.value = false }
}

// ---- 历史版本 ----
const detail = ref<any>(null); const detailLoading = ref(false)
async function openDetail(t: any) {
  detail.value = { ...t, reports: null }; detailLoading.value = true
  try { detail.value = await fetchTask(t.id) }
  catch (e) { toast(errorMessage(e, '加载失败'), 'err'); detail.value = null }
  finally { detailLoading.value = false }
}
</script>

<template>
  <div class="page-head">
    <div class="grow">
      <h1>今日报送</h1>
      <p class="sub">{{ isStore ? `${store.user?.storeName || ''} · ` : '' }}{{ date }} 共 {{ total }} 项任务，截止时间以任务为准。</p>
    </div>
  </div>

  <div class="filters">
    <div class="field"><label>业务日期</label><input v-model="date" type="date" class="input" @change="search" /></div>
    <div class="field"><label>状态</label>
      <select v-model="status" class="input" @change="search">
        <option value="">全部状态</option>
        <option v-for="(v, k) in TASK_STATUS" :key="k" :value="k">{{ v }}</option>
      </select></div>
    <div class="field grow"><label>条码 / 品名</label>
      <div style="position:relative">
        <Search :size="16" style="position:absolute;left:11px;top:11px;color:var(--faint)" />
        <input v-model="keyword" class="input" style="padding-left:34px" placeholder="输入条码或品名搜索"
          @keyup.enter="search" />
      </div></div>
    <button class="btn" @click="search">查询</button>
  </div>

  <div class="table-wrap">
    <StateBlock v-if="loading" kind="loading" />
    <StateBlock v-else-if="error" kind="error" :desc="error" @retry="load" />
    <StateBlock v-else-if="!items.length" kind="empty" title="没有符合条件的任务"
      desc="可能是当日清单未覆盖、筛选条件过窄，或任务尚未生成。监管员可在工作台补建当日任务。" />
    <table v-else>
      <thead><tr><th>商品</th><th>门店</th><th>状态</th><th>判定</th><th class="right">上次价格</th><th>截止</th><th></th></tr></thead>
      <tbody>
        <tr v-for="t in items" :key="t.id">
          <td><div class="main-line">{{ t.skuName }}</div>
            <div class="sub-line">{{ t.brand }} · {{ t.spec }} / {{ t.unit }}<template v-if="t.barcode"> · 条码 {{ t.barcode }}</template></div></td>
          <td><div class="main-line">{{ t.storeName }}</div><div class="sub-line">{{ t.areaName }} · {{ t.directionLabel }}</div></td>
          <td><span class="status" :class="toneOf(t.status)">{{ t.statusLabel || TASK_STATUS[t.status] || t.status }}</span>
            <div v-if="t.firstSubmittedAt" class="sub-line">{{ t.onTime ? '按时' : '补报' }} · {{ fmtTime(t.firstSubmittedAt) }}</div></td>
          <td><span v-if="t.judgement" class="status" :class="toneOf(t.judgement)">{{ t.judgementLabel || JUDGEMENT[t.judgement] }}</span>
            <span v-else class="muted">—</span>
            <div v-if="t.ticketId"><a href="#" @click.prevent="router.push(`/tickets/${t.ticketId}`)">工单 #{{ t.ticketId }}</a></div></td>
          <td class="right num">{{ fmtMoney(t.lastPrice) }}</td>
          <td class="num">{{ fmtTime(t.deadline) }}</td>
          <td><div class="row-actions">
            <button v-if="isStore && !t.reportId" class="btn sm primary" @click="openReport(t)">报送</button>
            <button v-if="isStore && t.reportId" class="btn sm" @click="openReport(t, true)">更正</button>
            <button class="btn sm ghost" @click="openDetail(t)">记录</button>
            <button v-if="isStore" class="btn sm ghost" @click="fbTask = t; fb = { actualSpec: '', note: '' }">档案问题</button>
          </div></td>
        </tr>
      </tbody>
    </table>
  </div>
  <div v-if="total > size" class="pager">
    <span>第 {{ page }} / {{ Math.ceil(total / size) }} 页</span>
    <button class="btn sm" :disabled="page <= 1" @click="page--; load()">上一页</button>
    <button class="btn sm" :disabled="page * size >= total" @click="page++; load()">下一页</button>
  </div>

  <!-- 报送 / 更正 -->
  <div v-if="task" class="overlay" @click.self="task = null">
    <div class="modal wide" role="dialog" aria-label="报送价格">
      <div class="modal-head">
        <div><h2>{{ form.isCorrection ? '更正报送' : '报送价格' }} · {{ task.skuName }}</h2>
          <div class="sub">{{ task.storeName }}（{{ task.areaName }} · {{ task.directionLabel }}）· {{ task.brand }} {{ task.spec }} / {{ task.unit }}</div></div>
        <div class="spacer" /><button class="icon-btn" aria-label="关闭" @click="task = null"><X :size="18" /></button>
      </div>

      <div v-if="step === 'result'" class="modal-body">
        <div class="banner" :class="result.judgement === 'R1_ALERT' ? 'danger' : result.judgement === 'NORMAL' || result.judgement === 'SKIPPED' ? 'ok' : ''" style="margin:0">
          {{ result.message || '提交成功' }}
        </div>
        <dl class="kv">
          <dt>任务编号</dt><dd>#{{ result.taskId }}（第 {{ result.version }} 版）</dd>
          <dt>提交时间</dt><dd>{{ fmtTime(result.submittedAt) }}{{ result.onTime != null ? (result.onTime ? ' · 按时' : ' · 补报') : '' }}</dd>
          <dt>判定结果</dt><dd><span class="status" :class="toneOf(result.judgement)">{{ result.judgementLabel || JUDGEMENT[result.judgement] }}</span></dd>
          <template v-if="result.referencePrice != null">
            <dt>参考价</dt><dd>{{ fmtMoney(result.referencePrice) }}，允许上浮 {{ fmtPct(result.upliftRatio != null ? result.upliftRatio * 100 : null) }}</dd>
            <dt>偏离率</dt><dd>{{ fmtPct(result.deviationRate) }}</dd>
          </template>
          <template v-if="result.ticketId"><dt>关联工单</dt>
            <dd><a href="#" @click.prevent="task = null; router.push(`/tickets/${result.ticketId}`)">工单 #{{ result.ticketId }}，点击查看</a></dd></template>
        </dl>
        <div class="modal-foot" style="border:none;padding:0">
          <button class="btn primary" @click="task = null">完成</button>
        </div>
      </div>

      <form v-else class="modal-body" @submit.prevent="step === 'form' ? toSummary() : submit()">
        <template v-if="step === 'form'">
          <div v-if="task.lastPrice != null" class="banner" style="margin:0">
            上次报送价 {{ fmtMoney(task.lastPrice) }}，供核对。价格框默认留空，请按货架实际价签填写。
          </div>
          <div class="field"><label>货架情况</label>
            <div class="seg">
              <button type="button" :class="{ on: form.reportType === 'NORMAL' }" @click="form.reportType = 'NORMAL'">正常在售<small>填普通单件价</small></button>
              <button type="button" :class="{ on: form.reportType === 'PROMO' }" @click="form.reportType = 'PROMO'">有条件优惠<small>普通价 + 优惠价</small></button>
              <button type="button" :class="{ on: form.reportType === 'CONDITION_ONLY' }" @click="form.reportType = 'CONDITION_ONLY'">仅有条件价<small>无普通价，转人工核对</small></button>
              <button type="button" :class="{ on: form.reportType === 'OUT_OF_STOCK' }" @click="form.reportType = 'OUT_OF_STOCK'">缺货<small>填原因，跳过比价</small></button>
            </div>
          </div>
          <div class="form-grid">
            <div v-if="needPrice" class="field"><label>普通顾客单件价（元 / {{ task.unit }}）</label>
              <input v-model="form.price" class="input num" inputmode="decimal" placeholder="如 2.50" /></div>
            <div v-if="needPromo" class="field"><label>优惠价（元）</label>
              <input v-model="form.promoPrice" class="input num" inputmode="decimal" placeholder="如 2.20" /></div>
            <div v-if="needPromo" class="field"><label>适用条件</label>
              <input v-model="form.promoCondition" class="input" placeholder="如：会员专享 / 满 2 件" /></div>
            <div v-if="needPromo" class="field"><label>优惠有效期至</label>
              <input v-model="form.promoValidTo" type="date" class="input" /></div>
            <div v-if="form.reportType === 'OUT_OF_STOCK'" class="field"><label>缺货原因</label>
              <input v-model="form.stockReason" class="input" placeholder="如：供应商延迟到货" /></div>
            <div class="field"><label>实际采集时间</label>
              <input v-model="form.collectedAt" type="datetime-local" class="input" /></div>
          </div>
          <PhotoUpload v-model="form.attachmentIds"
            :label="form.reportType === 'OUT_OF_STOCK' ? '货架照片' : '价签照片'" />
          <div v-if="isLate" class="field"><label>补报原因（已过截止时间）</label>
            <input v-model="form.lateReason" class="input" placeholder="说明逾期原因" /></div>
          <div v-if="form.isCorrection" class="field"><label>更正原因</label>
            <textarea v-model="form.correctionReason" class="input" placeholder="旧版本与判定保留，按新版本重新计算；更正不直接关闭已派发工单" /></div>
        </template>

        <template v-else>
          <h2>提交前确认</h2>
          <dl class="kv">
            <dt>门店 / 商品</dt><dd>{{ task.storeName }} · {{ task.skuName }}（{{ task.spec }} / {{ task.unit }}）</dd>
            <dt>货架情况</dt><dd>{{ REPORT_TYPE[form.reportType] }}</dd>
            <dt v-if="needPrice">普通单件价</dt><dd v-if="needPrice">{{ fmtMoney(Number(form.price)) }}</dd>
            <dt v-if="needPromo">优惠价</dt><dd v-if="needPromo">{{ fmtMoney(Number(form.promoPrice)) }}（{{ form.promoCondition }}，至 {{ form.promoValidTo }}）</dd>
            <dt v-if="form.reportType === 'OUT_OF_STOCK'">缺货原因</dt><dd v-if="form.reportType === 'OUT_OF_STOCK'">{{ form.stockReason }}</dd>
            <dt>采集时间</dt><dd>{{ fmtTime(form.collectedAt) }}</dd>
            <dt>照片</dt><dd>{{ form.attachmentIds.length }} 张</dd>
          </dl>
          <p class="muted small" style="margin:0">提交后系统按参考价规则即时判定；判定为偏高时自动生成待核查工单。</p>
        </template>

        <div v-if="formErr" class="banner danger" style="margin:0" role="alert">{{ formErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="step === 'summary' ? step = 'form' : task = null">
            {{ step === 'summary' ? '返回修改' : '取消' }}</button>
          <button class="btn primary" :disabled="busy">
            {{ step === 'form' ? '核对摘要' : busy ? '提交中…' : '确认提交' }}</button>
        </div>
      </form>
    </div>
  </div>

  <!-- 档案问题反馈 -->
  <div v-if="fbTask" class="overlay" @click.self="fbTask = null">
    <div class="modal" role="dialog" aria-label="反馈档案问题">
      <div class="modal-head"><div><h2>反馈档案问题</h2>
        <div class="sub">{{ fbTask.skuName }}（档案规格 {{ fbTask.spec }} / {{ fbTask.unit }}）</div></div>
        <div class="spacer" /><button class="icon-btn" aria-label="关闭" @click="fbTask = null"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitFeedback">
        <div class="field"><label>实物规格</label>
          <input v-model="fb.actualSpec" class="input" placeholder="如：实物为 500mL，档案写 550mL" /></div>
        <div class="field"><label>补充说明</label>
          <textarea v-model="fb.note" class="input" placeholder="选填" /></div>
        <p class="muted small" style="margin:0">监管员核对后调整后续清单；当日任务仍显示待处理，不能借用其他规格完成报送。</p>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="fbTask = null">取消</button>
          <button class="btn primary" :disabled="fbBusy">{{ fbBusy ? '提交中…' : '提交反馈' }}</button>
        </div>
      </form>
    </div>
  </div>

  <!-- 历史版本 -->
  <div v-if="detail" class="overlay" @click.self="detail = null">
    <div class="modal wide" role="dialog" aria-label="报送记录">
      <div class="modal-head"><div><h2>报送记录 · {{ detail.skuName }}</h2>
        <div class="sub">{{ detail.storeName }} · {{ detail.spec }} / {{ detail.unit }} · {{ detail.bizDate }}</div></div>
        <div class="spacer" /><button class="icon-btn" aria-label="关闭" @click="detail = null"><X :size="18" /></button></div>
      <div class="modal-body">
        <StateBlock v-if="detailLoading" kind="loading" />
        <StateBlock v-else-if="!detail.reports?.length" kind="empty" title="尚未报送" desc="该任务还没有提交记录。" />
        <div v-for="r in detail.reports" :key="r.id" class="card card-pad">
          <div style="display:flex;gap:10px;align-items:baseline;flex-wrap:wrap">
            <b>第 {{ r.version }} 版</b>
            <span class="tag">{{ REPORT_TYPE[r.reportType] || r.reportType }}</span>
            <span v-if="r.judgement" class="status" :class="toneOf(r.judgement)">{{ r.judgementLabel || JUDGEMENT[r.judgement] }}</span>
            <span class="muted small">{{ fmtTime(r.submittedAt) }}{{ r.onTime != null ? (r.onTime ? ' · 按时' : ' · 补报') : '' }}</span>
          </div>
          <dl class="kv" style="margin-top:12px">
            <dt v-if="r.price != null">普通单件价</dt><dd v-if="r.price != null">{{ fmtMoney(r.price) }}</dd>
            <dt v-if="r.promoPrice != null">优惠价</dt>
            <dd v-if="r.promoPrice != null">{{ fmtMoney(r.promoPrice) }}（{{ r.promoCondition }}）</dd>
            <dt v-if="r.stockReason">缺货原因</dt><dd v-if="r.stockReason">{{ r.stockReason }}</dd>
            <dt>采集时间</dt><dd>{{ fmtTime(r.collectedAt) }}</dd>
            <dt v-if="r.deviationRate != null">偏离率</dt><dd v-if="r.deviationRate != null">{{ fmtPct(r.deviationRate) }}</dd>
            <dt v-if="r.correctionReason">更正/补报原因</dt><dd v-if="r.correctionReason">{{ r.correctionReason }}</dd>
          </dl>
          <div v-if="r.attachmentIds?.length" class="photos" style="margin-top:12px">
            <AttachmentImg v-for="id in r.attachmentIds" :key="id" :id="id" />
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

