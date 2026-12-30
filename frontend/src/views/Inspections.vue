<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, X } from 'lucide-vue-next'
import { fetchInspections, createInspection, supplementInspection } from '../services/inspections'
import { fetchOrgTree, fetchSkus } from '../services/catalog'
import { errorMessage } from '../services/errors'
import { toast } from '../stores/ui'
import { JUDGEMENT } from '../config/labels'
import { nowLocal, fmtMoney, fmtTime, toneOf, validPrice } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'
import PhotoUpload from '../components/PhotoUpload.vue'

const router = useRouter()
const stores = ref<any[]>([]); const skus = ref<any[]>([])
const items = ref<any[]>([]); const total = ref(0); const page = ref(1); const size = 20
const loading = ref(true); const error = ref('')
const storeFilter = ref('')

async function loadMeta() {
  try {
    const tree = await fetchOrgTree()
    stores.value = tree.flatMap((r) => (r.areas || []).flatMap((a: any) =>
      (a.stores || []).map((s: any) => ({ ...s, areaName: a.name, regionName: r.name }))))
  } catch { /* 表单下拉为空时报错提示 */ }
  try { skus.value = await fetchSkus() } catch { /* 同上 */ }
}
async function load() {
  loading.value = true; error.value = ''
  try {
    const r = await fetchInspections({ storeId: storeFilter.value, page: page.value, size })
    items.value = r.items || []; total.value = r.total ?? items.value.length
  } catch (e) { error.value = errorMessage(e, '加载失败') }
  finally { loading.value = false }
}
onMounted(() => { loadMeta(); load() })

const showForm = ref(false); const busy = ref(false); const formErr = ref('')
const result = ref<any>(null)
const form = ref<any>({})
function openForm() {
  result.value = null; formErr.value = ''
  form.value = {
    storeId: stores.value[0]?.id ?? '', skuId: '', checkedAt: nowLocal(),
    shelfPrice: '', conditionType: 'NORMAL', conditionNote: '',
    hasReceipt: true, receiptPrice: '', receiptQty: '1', receiptAt: nowLocal(),
    attachmentIds: [] as number[],
  }
  showForm.value = true
}
const skuOptions = computed(() => skus.value)

async function submit() {
  const f = form.value; formErr.value = ''
  if (!f.storeId) { formErr.value = '请选择门店'; return }
  if (!f.skuId) { formErr.value = '请选择商品'; return }
  if (!validPrice(f.shelfPrice)) { formErr.value = '请填写标价（大于 0，最多两位小数）'; return }
  if (f.conditionType !== 'NORMAL' && !f.conditionNote.trim()) { formErr.value = '请填写标价适用条件与有效期'; return }
  if (f.hasReceipt && !validPrice(f.receiptPrice)) { formErr.value = '请填写小票结算单价，或取消勾选小票'; return }
  if (!f.attachmentIds.length) { formErr.value = '请上传价签照片（有小票时一并上传遮去个人信息的小票）'; return }
  busy.value = true
  const ts = (s: string) => (s.length === 16 ? s + ':00' : s)
  try {
    result.value = await createInspection({
      storeId: f.storeId, skuId: f.skuId, checkedAt: ts(f.checkedAt),
      shelfPrice: Number(f.shelfPrice), conditionType: f.conditionType,
      conditionNote: f.conditionNote.trim() || null,
      receiptPrice: f.hasReceipt ? Number(f.receiptPrice) : null,
      receiptQty: f.hasReceipt ? Number(f.receiptQty) || 1 : null,
      receiptAt: f.hasReceipt ? ts(f.receiptAt) : null,
      attachmentIds: f.attachmentIds,
    })
    load()
  } catch (e) { formErr.value = errorMessage(e, '提交失败，表单已保留，可重试') }
  finally { busy.value = false }
}

// 补证
const sup = ref<any>(null); const supBusy = ref(false); const supErr = ref('')
const supForm = ref<any>({})
function openSupplement(i: any) {
  sup.value = i; supErr.value = ''
  supForm.value = { receiptPrice: '', receiptQty: '1', receiptAt: nowLocal(), attachmentIds: [] as number[] }
}
async function submitSupplement() {
  const f = supForm.value; supErr.value = ''
  if (!validPrice(f.receiptPrice)) { supErr.value = '请填写小票结算单价'; return }
  supBusy.value = true
  try {
    const r = await supplementInspection(sup.value.id, {
      receiptPrice: Number(f.receiptPrice), receiptQty: Number(f.receiptQty) || 1,
      receiptAt: f.receiptAt.length === 16 ? f.receiptAt + ':00' : f.receiptAt,
      attachmentIds: f.attachmentIds,
    })
    toast(`补证完成：${r.judgementLabel || JUDGEMENT[r.judgement] || ''}`)
    sup.value = null; load()
  } catch (e) { supErr.value = errorMessage(e, '补证失败') }
  finally { supBusy.value = false }
}
</script>

<template>
  <div class="page-head">
    <div class="grow"><h1>现场巡检</h1>
      <p class="sub">核对价签标价与小票结算价，同条件相差 0.01 元即生成预警工单。</p></div>
    <button class="btn primary" @click="openForm"><Plus :size="16" />新建巡检</button>
  </div>

  <div class="filters">
    <div class="field"><label>门店</label>
      <select v-model="storeFilter" class="input" @change="page = 1; load()">
        <option value="">全部分配门店</option>
        <option v-for="s in stores" :key="s.id" :value="s.id">{{ s.areaName }} · {{ s.directionLabel }} · {{ s.name }}</option>
      </select></div>
  </div>

  <div class="section-head"><h2>巡检记录</h2><span class="muted small">共 {{ total }} 条</span></div>
  <div class="table-wrap">
    <StateBlock v-if="loading" kind="loading" />
    <StateBlock v-else-if="error" kind="error" :desc="error" @retry="load" />
    <StateBlock v-else-if="!items.length" kind="empty" title="暂无巡检记录"
      desc="点「新建巡检」，依次选店、选商品、记录价签与小票。" />
    <table v-else>
      <thead><tr><th>门店 / 商品</th><th class="right">标价</th><th class="right">小票单价</th><th>判定</th><th>检查时间</th><th></th></tr></thead>
      <tbody>
        <tr v-for="i in items" :key="i.id">
          <td><div class="main-line">{{ i.storeName }}</div>
            <div class="sub-line">{{ i.skuName }} {{ i.spec }} / {{ i.unit }}</div></td>
          <td class="right num">{{ fmtMoney(i.shelfPrice) }}
            <div v-if="i.conditionType && i.conditionType !== 'NORMAL'" class="sub-line">{{ i.conditionNote || '条件价' }}</div></td>
          <td class="right num">{{ fmtMoney(i.receiptPrice) }}
            <div v-if="i.diffAmount != null" class="sub-line">差 {{ fmtMoney(Math.abs(i.diffAmount)) }}{{ i.direction === 'HIGH' ? '（高收）' : i.direction === 'LOW' ? '（低收）' : '' }}</div></td>
          <td><span class="status" :class="toneOf(i.judgement)">{{ i.judgementLabel || JUDGEMENT[i.judgement] || '—' }}</span>
            <div v-if="i.ticketId"><a href="#" @click.prevent="router.push(`/tickets/${i.ticketId}`)">工单 #{{ i.ticketId }}</a></div></td>
          <td class="num">{{ fmtTime(i.checkedAt) }}</td>
          <td class="right">
            <button v-if="i.judgement === 'PENDING_EVIDENCE' || i.receiptPrice == null"
              class="btn sm" @click="openSupplement(i)">补证</button>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
  <div v-if="total > size" class="pager">
    <span>第 {{ page }} / {{ Math.ceil(total / size) }} 页</span>
    <button class="btn sm" :disabled="page <= 1" @click="page--; load()">上一页</button>
    <button class="btn sm" :disabled="page * size >= total" @click="page++; load()">下一页</button>
  </div>

  <!-- 新建巡检 -->
  <div v-if="showForm" class="overlay" @click.self="showForm = false">
    <div class="modal wide" role="dialog" aria-label="新建巡检">
      <div class="modal-head"><h2>新建巡检</h2><div class="spacer" />
        <button class="icon-btn" aria-label="关闭" @click="showForm = false"><X :size="18" /></button></div>

      <div v-if="result" class="modal-body">
        <div class="banner" :class="result.judgement === 'R2_ALERT' ? 'danger' : result.judgement === 'NORMAL' ? 'ok' : ''" style="margin:0">
          {{ result.judgementLabel || JUDGEMENT[result.judgement] }}
          <template v-if="result.diffAmount != null">，差额 {{ fmtMoney(Math.abs(result.diffAmount)) }}{{ result.direction === 'HIGH' ? '（高收）' : result.direction === 'LOW' ? '（低收）' : '' }}</template>
        </div>
        <dl class="kv">
          <dt>巡检编号</dt><dd>#{{ result.inspectionId }}</dd>
          <template v-if="result.ticketId"><dt>关联工单</dt>
            <dd><a href="#" @click.prevent="showForm = false; router.push(`/tickets/${result.ticketId}`)">工单 #{{ result.ticketId }}，点击查看</a></dd></template>
          <template v-if="result.judgement === 'PENDING_EVIDENCE'"><dt>下一步</dt><dd>缺少小票，记录已保存，可在列表中补证后重新判定。</dd></template>
          <template v-if="result.judgement === 'CONDITION_PENDING'"><dt>下一步</dt><dd>标价条件无法与交易条件匹配，已交监管员核实。</dd></template>
        </dl>
        <div class="modal-foot" style="border:none;padding:0">
          <button class="btn" @click="openForm">再记一条</button>
          <button class="btn primary" @click="showForm = false">完成</button>
        </div>
      </div>

      <form v-else class="modal-body" @submit.prevent="submit">
        <div class="form-grid">
          <div class="field"><label>门店</label>
            <select v-model="form.storeId" class="input">
              <option value="" disabled>选择门店</option>
              <option v-for="s in stores" :key="s.id" :value="s.id">{{ s.areaName }} · {{ s.directionLabel }} · {{ s.name }}</option>
            </select>
            <span v-if="!stores.length" class="hint">未加载到分配门店，请刷新重试</span></div>
          <div class="field"><label>商品（SKU）</label>
            <select v-model="form.skuId" class="input">
              <option value="" disabled>选择商品</option>
              <option v-for="s in skuOptions" :key="s.id" :value="s.id">{{ s.name }} · {{ s.brand }} {{ s.spec }} / {{ s.unit }}</option>
            </select></div>
          <div class="field"><label>检查时间</label>
            <input v-model="form.checkedAt" type="datetime-local" class="input" /></div>
        </div>

        <h2 style="margin-top:4px">价签标价</h2>
        <div class="form-grid">
          <div class="field"><label>标价（元，同一计价单位）</label>
            <input v-model="form.shelfPrice" class="input num" inputmode="decimal" placeholder="如 2.50" /></div>
          <div class="field"><label>标价条件</label>
            <select v-model="form.conditionType" class="input">
              <option value="NORMAL">普通价（无条件）</option>
              <option value="MEMBER">会员价</option>
              <option value="OTHER">其他条件价</option>
            </select></div>
          <div v-if="form.conditionType !== 'NORMAL'" class="field"><label>适用条件与有效期</label>
            <input v-model="form.conditionNote" class="input" placeholder="如：会员 2.20，普通 2.50，至 12-31" /></div>
        </div>

        <h2 style="margin-top:4px">小票结算</h2>
        <label style="display:flex;gap:8px;align-items:center;font-size:13.5px">
          <input v-model="form.hasReceipt" type="checkbox" style="width:16px;height:16px;accent-color:var(--accent)" />
          有小票（无小票可先保存，之后补证）
        </label>
        <div v-if="form.hasReceipt" class="form-grid">
          <div class="field"><label>结算单价（元）</label>
            <input v-model="form.receiptPrice" class="input num" inputmode="decimal" placeholder="如 2.80" />
            <span class="hint">按同一计价单位录入，不从整单应付额反推</span></div>
          <div class="field"><label>数量</label>
            <input v-model="form.receiptQty" class="input num" inputmode="numeric" /></div>
          <div class="field"><label>交易时间</label>
            <input v-model="form.receiptAt" type="datetime-local" class="input" /></div>
        </div>

        <PhotoUpload v-model="form.attachmentIds" label="价签 / 小票照片" />
        <div v-if="formErr" class="banner danger" style="margin:0" role="alert">{{ formErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="showForm = false">取消</button>
          <button class="btn primary" :disabled="busy">{{ busy ? '提交中…' : '提交判定' }}</button>
        </div>
      </form>
    </div>
  </div>

  <!-- 补证 -->
  <div v-if="sup" class="overlay" @click.self="sup = null">
    <div class="modal" role="dialog" aria-label="巡检补证">
      <div class="modal-head"><div><h2>补证 · 巡检 #{{ sup.id }}</h2>
        <div class="sub">{{ sup.storeName }} · {{ sup.skuName }} {{ sup.spec }}，标价 {{ fmtMoney(sup.shelfPrice) }}</div></div>
        <div class="spacer" /><button class="icon-btn" aria-label="关闭" @click="sup = null"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitSupplement">
        <div class="form-grid">
          <div class="field"><label>小票结算单价（元）</label>
            <input v-model="supForm.receiptPrice" class="input num" inputmode="decimal" /></div>
          <div class="field"><label>数量</label>
            <input v-model="supForm.receiptQty" class="input num" inputmode="numeric" /></div>
          <div class="field"><label>交易时间</label>
            <input v-model="supForm.receiptAt" type="datetime-local" class="input" /></div>
        </div>
        <PhotoUpload v-model="supForm.attachmentIds" label="小票照片（遮去个人信息）" />
        <div v-if="supErr" class="banner danger" style="margin:0">{{ supErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="sup = null">取消</button>
          <button class="btn primary" :disabled="supBusy">{{ supBusy ? '提交中…' : '提交并重新判定' }}</button>
        </div>
      </form>
    </div>
  </div>
</template>
