<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, X } from 'lucide-vue-next'
import { fetchTicket, submitTicketAction } from '../services/tickets'
import { errorMessage, errorStatus } from '../services/errors'
import { store } from '../stores/session'
import { toast } from '../stores/ui'
import { TICKET_STATUS, REPORT_TYPE } from '../config/labels'
import { fmtMoney, fmtPct, fmtTime, toneOf } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'
import PhotoUpload from '../components/PhotoUpload.vue'
import AttachmentImg from '../components/AttachmentImg.vue'

const route = useRoute(); const router = useRouter()
const t = ref<any>(null); const loading = ref(true); const error = ref('')
const role = computed(() => store.user?.role)

async function load() {
  loading.value = true; error.value = ''
  try { t.value = await fetchTicket(route.params.id as string) }
  catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
onMounted(load)

// 当前可执行动作（与 PRD 状态机一致，服务端再校验，冲突返回 409）
const ACTIONS: Record<string, { label: string; roles: string[]; from: string[]; primary?: boolean; danger?: boolean }> = {
  DISPATCH: { label: '派发整改', roles: ['REGULATOR'], from: ['PENDING_CHECK'], primary: true },
  EXCLUDE: { label: '排除（误报/有合理依据）', roles: ['REGULATOR'], from: ['PENDING_CHECK'] },
  SUBMIT_RECTIFY: { label: '提交整改', roles: ['STORE'], from: ['PENDING_RECTIFY'], primary: true },
  APPROVE: { label: '办结', roles: ['REGULATOR'], from: ['PENDING_REVIEW'], primary: true },
  RETURN: { label: '退回补正', roles: ['REGULATOR'], from: ['PENDING_REVIEW'] },
  EXTEND: { label: '延期', roles: ['REGULATOR'], from: ['PENDING_RECTIFY', 'PENDING_REVIEW'] },
}
const available = computed(() =>
  Object.entries(ACTIONS)
    .filter(([, a]) => t.value && a.from.includes(t.value.status) && role.value && a.roles.includes(role.value))
    .map(([key, a]) => ({ key, ...a })))

const action = ref<string>(''); const busy = ref(false); const formErr = ref('')
const form = ref<any>({})
function openAction(key: string) {
  action.value = key; formErr.value = ''
  const due = new Date(Date.now() + 48 * 3600 * 1000)
  const p = (n: number) => String(n).padStart(2, '0')
  form.value = {
    opinion: '', requirement: '', attachmentIds: [] as number[],
    dueAt: `${due.getFullYear()}-${p(due.getMonth() + 1)}-${p(due.getDate())}T${p(due.getHours())}:${p(due.getMinutes())}`,
  }
}
async function submitAction() {
  const f = form.value; formErr.value = ''
  if (action.value === 'DISPATCH' && !f.requirement.trim()) { formErr.value = '请填写整改要求'; return }
  if (['EXCLUDE', 'RETURN', 'EXTEND'].includes(action.value) && !f.opinion.trim()) {
    formErr.value = action.value === 'EXCLUDE' ? '请填写排除理由' : action.value === 'RETURN' ? '请填写不通过原因及补正要求' : '请填写延期原因'; return
  }
  if (action.value === 'SUBMIT_RECTIFY' && !f.opinion.trim()) { formErr.value = '请填写整改措施与完成时间'; return }
  if (action.value === 'SUBMIT_RECTIFY' && !f.attachmentIds.length) {
    formErr.value = t.value.ruleType === 'R2' ? 'R2 整改须附新价签与小票照片' : '请上传整改凭证'; return
  }
  if (['DISPATCH', 'EXTEND'].includes(action.value) && new Date(f.dueAt) <= new Date()) {
    formErr.value = '期限须为未来时间'; return
  }
  busy.value = true
  try {
    const r = await submitTicketAction(t.value.id, {
      action: action.value,
      opinion: f.opinion.trim() || null,
      requirement: action.value === 'DISPATCH' ? f.requirement.trim() : null,
      dueAt: ['DISPATCH', 'EXTEND'].includes(action.value)
        ? (f.dueAt.length === 16 ? f.dueAt + ':00' : f.dueAt) : null,
      attachmentIds: f.attachmentIds,
    })
    toast(`工单已更新：${r.statusLabel || TICKET_STATUS[r.status] || ''}`)
    action.value = ''; load()
  } catch (e) {
    formErr.value = errorStatus(e) === 409
      ? `${errorMessage(e, '提交失败')}。记录可能已被他人处理，请刷新核对（意见已保留）。`
      : errorMessage(e, '提交失败，意见已保留，可重试')
  } finally { busy.value = false }
}

const ev = computed(() => t.value?.evidence || {})
</script>

<template>
  <button class="btn ghost sm" style="margin-bottom:14px" @click="router.push('/tickets')">
    <ArrowLeft :size="15" />返回工单列表</button>

  <StateBlock v-if="loading" kind="loading" />
  <div v-else-if="error" class="card"><StateBlock kind="error" :desc="error" @retry="load" /></div>

  <template v-else-if="t">
    <div class="page-head">
      <div class="grow">
        <h1 style="display:flex;gap:12px;align-items:center;flex-wrap:wrap">
          <span class="tag" :class="t.ruleType === 'R1' ? 'r1' : 'r2'" style="height:26px;padding:0 10px;font-size:13px">{{ t.ruleType }}</span>
          工单 #{{ t.id }}
          <span class="status" :class="toneOf(t.status)" style="font-size:15px">{{ t.statusLabel || TICKET_STATUS[t.status] }}</span>
          <span v-if="t.overdue" class="status danger">已逾期</span>
        </h1>
        <p class="sub">{{ t.storeName }} · {{ t.skuName }} {{ t.spec }} / {{ t.unit }} · 建单 {{ fmtTime(t.createdAt) }}
          <template v-if="t.dueAt"> · 整改期限 {{ fmtTime(t.dueAt) }}</template>
          <template v-if="t.assigneeName"> · 责任人 {{ t.assigneeName }}</template></p>
      </div>
      <div class="row-actions">
        <button v-for="a in available" :key="a.key" class="btn" :class="{ primary: a.primary }"
          @click="openAction(a.key)">{{ a.label }}</button>
      </div>
    </div>

    <div v-if="!available.length && !['CLOSED', 'EXCLUDED'].includes(t.status)" class="banner">
      当前状态为「{{ t.statusLabel || TICKET_STATUS[t.status] }}」，你没有可执行的操作，等待对方处理。
    </div>

    <div class="card card-pad">
      <h2>问题与计算依据</h2>
      <p style="margin:10px 0 0">{{ t.summary }}</p>
      <dl class="kv" style="margin-top:14px">
        <template v-if="t.ruleType === 'R1'">
          <dt>判定规则</dt><dd>报送价 P &gt; 参考价 B ×（1 + 允许上浮 T）时预警</dd>
          <dt v-if="ev.report?.price != null">报送价 P</dt><dd v-if="ev.report?.price != null">{{ fmtMoney(ev.report.price) }}</dd>
          <dt v-if="ev.reference">参考价 B</dt>
          <dd v-if="ev.reference">{{ fmtMoney(ev.reference.referencePrice) }}，允许上浮 {{ fmtPct(ev.reference.upliftRatio != null ? ev.reference.upliftRatio * 100 : null) }}
            <span class="muted">（{{ ev.reference.regionName }} · 来源 {{ ev.reference.source }} · 采样 {{ ev.reference.sampledOn }}）</span></dd>
          <dt v-if="t.deviationRate != null">偏离率</dt><dd v-if="t.deviationRate != null">{{ fmtPct(t.deviationRate) }}</dd>
        </template>
        <template v-else>
          <dt>判定规则</dt><dd>同条件小票结算单价与标价相差 ≥ 0.01 元时预警</dd>
          <dt v-if="ev.inspection">标价</dt><dd v-if="ev.inspection">{{ fmtMoney(ev.inspection.shelfPrice) }}
            <span v-if="ev.inspection.conditionNote" class="muted">（{{ ev.inspection.conditionNote }}）</span></dd>
          <dt v-if="ev.inspection">小票单价</dt><dd v-if="ev.inspection">{{ fmtMoney(ev.inspection.receiptPrice) }}</dd>
          <dt v-if="t.diffAmount != null">差额</dt>
          <dd v-if="t.diffAmount != null">{{ fmtMoney(Math.abs(t.diffAmount)) }}{{ t.diffAmount > 0 ? '（高收）' : t.diffAmount < 0 ? '（低收）' : '' }}</dd>
        </template>
        <dt v-if="t.requirement">整改要求</dt><dd v-if="t.requirement">{{ t.requirement }}</dd>
      </dl>
    </div>

    <div class="section">
      <div class="section-head"><h2>证据对照</h2></div>
      <div class="form-grid" style="grid-template-columns:repeat(auto-fit,minmax(280px,1fr))">
        <div v-if="ev.report" class="card card-pad">
          <h2>门店报送（第 {{ ev.report.version }} 版）</h2>
          <dl class="kv" style="margin-top:12px">
            <dt>货架情况</dt><dd>{{ REPORT_TYPE[ev.report.reportType] || ev.report.reportType }}</dd>
            <dt v-if="ev.report.price != null">普通单件价</dt><dd v-if="ev.report.price != null">{{ fmtMoney(ev.report.price) }}</dd>
            <dt v-if="ev.report.promoPrice != null">优惠价</dt>
            <dd v-if="ev.report.promoPrice != null">{{ fmtMoney(ev.report.promoPrice) }}（{{ ev.report.promoCondition }}）</dd>
            <dt>采集 / 提交</dt><dd>{{ fmtTime(ev.report.collectedAt) }} / {{ fmtTime(ev.report.submittedAt) }}</dd>
          </dl>
          <div v-if="ev.report.attachmentIds?.length" class="photos" style="margin-top:12px">
            <AttachmentImg v-for="id in ev.report.attachmentIds" :key="id" :id="id" />
          </div>
        </div>
        <div v-if="ev.inspection" class="card card-pad">
          <h2>现场巡检 #{{ ev.inspection.id }}</h2>
          <dl class="kv" style="margin-top:12px">
            <dt>标价</dt><dd>{{ fmtMoney(ev.inspection.shelfPrice) }}
              <span v-if="ev.inspection.conditionNote" class="muted">（{{ ev.inspection.conditionNote }}）</span></dd>
            <dt>小票单价</dt><dd>{{ fmtMoney(ev.inspection.receiptPrice) }}
              <span v-if="ev.inspection.receiptQty" class="muted">× {{ ev.inspection.receiptQty }}</span></dd>
            <dt>检查 / 交易</dt><dd>{{ fmtTime(ev.inspection.checkedAt) }} / {{ fmtTime(ev.inspection.receiptAt) }}</dd>
            <dt v-if="ev.inspection.inspectorName">巡检员</dt><dd v-if="ev.inspection.inspectorName">{{ ev.inspection.inspectorName }}</dd>
          </dl>
          <div v-if="ev.inspection.attachmentIds?.length" class="photos" style="margin-top:12px">
            <AttachmentImg v-for="id in ev.inspection.attachmentIds" :key="id" :id="id" />
          </div>
        </div>
        <div v-if="ev.reference" class="card card-pad">
          <h2>参考价版本</h2>
          <dl class="kv" style="margin-top:12px">
            <dt>参考价</dt><dd>{{ fmtMoney(ev.reference.referencePrice) }}，上浮 {{ fmtPct(ev.reference.upliftRatio != null ? ev.reference.upliftRatio * 100 : null) }}</dd>
            <dt>来源</dt><dd>{{ ev.reference.source }}</dd>
            <dt>采样日期</dt><dd>{{ ev.reference.sampledOn }}</dd>
            <dt>有效期</dt><dd>{{ fmtTime(ev.reference.validFrom) }} 至 {{ fmtTime(ev.reference.validTo) }}</dd>
          </dl>
          <div v-if="ev.reference.attachmentIds?.length" class="photos" style="margin-top:12px">
            <AttachmentImg v-for="id in ev.reference.attachmentIds" :key="id" :id="id" />
          </div>
        </div>
      </div>
    </div>

    <div v-if="t.related?.length" class="section">
      <div class="section-head"><h2>同店同商品其他工单</h2><span class="muted small">R1 与 R2 独立核查，互不影响</span></div>
      <div class="table-wrap"><table>
        <thead><tr><th>工单</th><th>问题</th><th>状态</th><th>建单时间</th></tr></thead>
        <tbody>
          <tr v-for="r in t.related" :key="r.id" class="clickable" @click="router.push(`/tickets/${r.id}`)">
            <td><span class="tag" :class="r.ruleType === 'R1' ? 'r1' : 'r2'">{{ r.ruleType }}</span> #{{ r.id }}</td>
            <td>{{ r.summary }}</td>
            <td><span class="status" :class="toneOf(r.status)">{{ r.statusLabel || TICKET_STATUS[r.status] }}</span></td>
            <td class="num">{{ fmtTime(r.createdAt) }}</td>
          </tr>
        </tbody></table></div>
    </div>

    <div class="section">
      <div class="section-head"><h2>处置时间线</h2></div>
      <div class="card card-pad">
        <StateBlock v-if="!t.flows?.length" kind="empty" title="暂无处置记录" desc="派发、整改、复核等操作会记录在这里。" />
        <div v-else class="timeline">
          <div v-for="f in t.flows" :key="f.id" class="tl-item">
            <div class="tl-rail"><div class="tl-dot" /><div class="tl-line" /></div>
            <div class="tl-body">
              <div class="head"><b>{{ f.actionLabel || f.action }}</b>
                <span class="muted small">{{ f.operatorName }} · {{ fmtTime(f.createdAt) }}</span></div>
              <div v-if="f.opinion" class="opinion">{{ f.opinion }}</div>
              <div v-if="f.attachmentIds?.length" class="photos" style="margin-top:10px">
                <AttachmentImg v-for="id in f.attachmentIds" :key="id" :id="id" />
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </template>

  <!-- 动作表单 -->
  <div v-if="action" class="overlay" @click.self="action = ''">
    <div class="modal" role="dialog" :aria-label="ACTIONS[action]?.label">
      <div class="modal-head"><h2>{{ ACTIONS[action]?.label }}</h2><div class="spacer" />
        <button class="icon-btn" aria-label="关闭" @click="action = ''"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitAction">
        <template v-if="action === 'DISPATCH'">
          <div class="field"><label>问题与整改要求</label>
            <textarea v-model="form.requirement" class="input" placeholder="如：将收银价修正为标价，上传新价签与小票" /></div>
          <div class="field"><label>整改期限（默认 48 小时）</label>
            <input v-model="form.dueAt" type="datetime-local" class="input" /></div>
          <div class="field"><label>核查意见</label>
            <textarea v-model="form.opinion" class="input" placeholder="选填" /></div>
        </template>
        <template v-else-if="action === 'EXTEND'">
          <div class="field"><label>新期限（原期限与逾期事实保留）</label>
            <input v-model="form.dueAt" type="datetime-local" class="input" /></div>
          <div class="field"><label>延期原因</label>
            <textarea v-model="form.opinion" class="input" /></div>
        </template>
        <template v-else>
          <div class="field">
            <label>{{ action === 'EXCLUDE' ? '排除理由' : action === 'RETURN' ? '不通过原因及补正要求'
              : action === 'SUBMIT_RECTIFY' ? '整改措施与完成时间' : '复核意见' }}</label>
            <textarea v-model="form.opinion" class="input"
              :placeholder="action === 'SUBMIT_RECTIFY' && t?.ruleType === 'R2' ? '如：已修正收银价为 2.50 元，附新价签与小票' : ''" /></div>
        </template>
        <PhotoUpload v-model="form.attachmentIds"
          :label="action === 'SUBMIT_RECTIFY' ? '整改凭证' : '凭证（选填）'" />
        <div v-if="formErr" class="banner danger" style="margin:0" role="alert">{{ formErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="action = ''">取消</button>
          <button class="btn primary" :disabled="busy">{{ busy ? '提交中…' : '确认' + ACTIONS[action]?.label }}</button>
        </div>
      </form>
    </div>
  </div>
</template>
