<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { Plus, X, Search } from 'lucide-vue-next'
import {
  fetchRules, createRule, saveSku, fetchSupervisionList, createSupervisionItem,
  stopSupervisionItem, fetchUsers, createRegion as createRegionRequest,
  createArea as createAreaRequest, createStore as createStoreRequest,
  disableStore as disableStoreRequest, createUser, setUserEnabled, fetchFeedbacks,
} from '../services/admin'
import { fetchOrgTree, fetchSkus } from '../services/catalog'
import { errorMessage } from '../services/errors'
import { store } from '../stores/session'
import { toast } from '../stores/ui'
import { ROLE_LABEL } from '../config/labels'
import { today, fmtMoney, fmtPct, fmtTime, validPrice } from '../utils/format'
import StateBlock from '../components/StateBlock.vue'
import PhotoUpload from '../components/PhotoUpload.vue'

const isAdmin = computed(() => store.user?.role === 'ADMIN')
const tab = ref<'rules' | 'skus' | 'list' | 'org' | 'feedbacks'>('rules')
const tree = ref<any[]>([]); const skus = ref<any[]>([])
const stores = computed(() => tree.value.flatMap((r) => (r.areas || []).flatMap((a: any) =>
  (a.stores || []).map((s: any) => ({ ...s, areaName: a.name, regionId: r.id, regionName: r.name })))))
const errMsg = errorMessage

async function loadBase() {
  try { tree.value = await fetchOrgTree() } catch { /* 各 tab 内再报 */ }
  try { skus.value = await fetchSkus() } catch { /* 同上 */ }
}
onMounted(() => { loadBase(); loadRules() })
function switchTab(t: typeof tab.value) {
  tab.value = t
  if (t === 'rules') loadRules(); if (t === 'skus') loadSkus()
  if (t === 'list') loadList(); if (t === 'org') loadUsers(); if (t === 'feedbacks') loadFeedbacks()
}

// ---------- 参考价 ----------
const rules = ref<any[]>([]); const rulesLoading = ref(false); const rulesErr = ref('')
const ruleRegion = ref(''); const ruleSku = ref('')
async function loadRules() {
  rulesLoading.value = true; rulesErr.value = ''
  try { rules.value = await fetchRules({ regionId: ruleRegion.value, skuId: ruleSku.value }) }
  catch (e) { rulesErr.value = errMsg(e, '加载失败') } finally { rulesLoading.value = false }
}
const showRule = ref(false); const ruleBusy = ref(false); const ruleErr = ref('')
const ruleForm = ref<any>({})
function openRule() {
  ruleErr.value = ''
  const from = `${today()}T00:00`
  const toDate = new Date(Date.now() + 30 * 86400e3)
  const p = (n: number) => String(n).padStart(2, '0')
  ruleForm.value = {
    regionId: store.user?.regionId || tree.value[0]?.id || '', skuId: '',
    referencePrice: '', upliftPct: '20', source: '', sampledOn: today(),
    validFrom: from, validTo: `${toDate.getFullYear()}-${p(toDate.getMonth() + 1)}-${p(toDate.getDate())}T00:00`,
    attachmentIds: [] as number[],
  }
  showRule.value = true
}
// 覆盖预览：该片区门店 + 与现有版本时段冲突检测（前端预检，服务端 409 兜底）
const rulePreview = computed(() => {
  const f = ruleForm.value
  const covered = stores.value.filter((s) => s.regionId === Number(f.regionId))
  const conflicts = rules.value.filter((r) =>
    r.regionId === Number(f.regionId) && r.skuId === Number(f.skuId) &&
    f.validFrom && f.validTo &&
    new Date(f.validFrom) < new Date(r.validTo) && new Date(r.validFrom) < new Date(f.validTo))
  return { covered, conflicts }
})
async function submitRule() {
  const f = ruleForm.value; ruleErr.value = ''
  if (!f.regionId || !f.skuId) { ruleErr.value = '请选择片区与商品'; return }
  if (!validPrice(f.referencePrice)) { ruleErr.value = '参考价须为正数，最多两位小数'; return }
  if (f.upliftPct === '' || Number(f.upliftPct) < 0) { ruleErr.value = '允许上浮比例不得为负'; return }
  if (!f.source.trim()) { ruleErr.value = '请填写来源门店或采价渠道'; return }
  if (new Date(f.validTo) <= new Date(f.validFrom)) { ruleErr.value = '有效期结束须晚于开始（含开始、不含结束）'; return }
  if (rulePreview.value.conflicts.length) { ruleErr.value = '与已有版本时段重叠，请衔接起止时间后再发布'; return }
  ruleBusy.value = true
  const ts = (s: string) => (s.length === 16 ? s + ':00' : s)
  try {
    await createRule({
      regionId: f.regionId, skuId: f.skuId, referencePrice: Number(f.referencePrice),
      upliftRatio: Number(f.upliftPct) / 100, source: f.source.trim(), sampledOn: f.sampledOn,
      validFrom: ts(f.validFrom), validTo: ts(f.validTo), attachmentIds: f.attachmentIds,
    })
    toast('参考价已发布，待补基准记录已自动重算'); showRule.value = false; loadRules()
  } catch (e) { ruleErr.value = errMsg(e, '发布失败') } finally { ruleBusy.value = false }
}

// ---------- SKU 档案 ----------
const skuKeyword = ref(''); const skuLoading = ref(false); const skuErr = ref('')
async function loadSkus() {
  skuLoading.value = true; skuErr.value = ''
  try { skus.value = await fetchSkus(skuKeyword.value) }
  catch (e) { skuErr.value = errMsg(e, '加载失败') } finally { skuLoading.value = false }
}
const showSku = ref(false); const skuBusy = ref(false); const skuFormErr = ref(''); const skuForm = ref<any>({})
function openSku(s?: any) {
  skuFormErr.value = ''
  skuForm.value = s ? { ...s } : { code: '', name: '', brand: '', spec: '', packQty: 1, unit: '瓶', category: '', barcode: '' }
  showSku.value = true
}
async function submitSku() {
  const f = skuForm.value; skuFormErr.value = ''
  if (!f.code.trim() || !f.name.trim() || !f.spec.trim() || !f.unit.trim()) {
    skuFormErr.value = '编码、品名、规格、计价单位为必填'; return
  }
  skuBusy.value = true
  const body = { ...f, packQty: Number(f.packQty) || 1, barcode: f.barcode?.trim() || null }
  try {
    await saveSku(body)
    toast('商品档案已保存'); showSku.value = false; loadSkus()
  } catch (e) { skuFormErr.value = errMsg(e, '保存失败') } finally { skuBusy.value = false }
}

// ---------- 监管清单 ----------
const listItems = ref<any[]>([]); const listLoading = ref(false); const listErr = ref(''); const listStore = ref('')
async function loadList() {
  listLoading.value = true; listErr.value = ''
  try { listItems.value = await fetchSupervisionList(listStore.value) }
  catch (e) { listErr.value = errMsg(e, '加载失败') } finally { listLoading.value = false }
}
const showList = ref(false); const listBusy = ref(false); const listFormErr = ref(''); const listForm = ref<any>({})
function openList() {
  listFormErr.value = ''
  listForm.value = { storeId: stores.value[0]?.id ?? '', skuId: '', validFrom: today(), validTo: '' }
  showList.value = true
}
async function submitList() {
  const f = listForm.value; listFormErr.value = ''
  if (!f.storeId || !f.skuId || !f.validFrom) { listFormErr.value = '请选择门店、商品与起始日期'; return }
  if (f.validTo && f.validTo < f.validFrom) { listFormErr.value = '结束日期不能早于起始日期'; return }
  listBusy.value = true
  try {
    await createSupervisionItem({ storeId: f.storeId, skuId: f.skuId, validFrom: f.validFrom, validTo: f.validTo || null })
    toast('清单已新增，次日起生成报送任务'); showList.value = false; loadList()
  } catch (e) { listFormErr.value = errMsg(e, '新增失败') } finally { listBusy.value = false }
}
async function stopList(item: any) {
  if (!confirm(`停用「${item.storeName} · ${item.skuName}」？停用从次日生效，历史任务保留。`)) return
  try {
    await stopSupervisionItem(item.id, today())
    toast('已停用，次日起不再生成任务'); loadList()
  } catch (e) { toast(errMsg(e, '停用失败'), 'err') }
}

// ---------- 组织与账号（管理员） ----------
const users = ref<any[]>([]); const usersLoading = ref(false); const usersErr = ref('')
async function loadUsers() {
  if (!isAdmin.value) return
  usersLoading.value = true; usersErr.value = ''
  try { users.value = await fetchUsers() }
  catch (e) { usersErr.value = errMsg(e, '加载失败') } finally { usersLoading.value = false }
}
const orgForm = ref({ regionName: '', areaRegionId: '', areaName: '', storeAreaId: '', storeCode: '', storeName: '', direction: 'NORTH', manager: '' })
async function createRegion() {
  if (!orgForm.value.regionName.trim()) return
  try { await createRegionRequest(orgForm.value.regionName.trim()); toast('片区已创建'); orgForm.value.regionName = ''; loadBase() }
  catch (e) { toast(errMsg(e, '创建失败'), 'err') }
}
async function createArea() {
  if (!orgForm.value.areaRegionId || !orgForm.value.areaName.trim()) { toast('请选择片区并填写服务区名称', 'err'); return }
  try { await createAreaRequest({ regionId: orgForm.value.areaRegionId, name: orgForm.value.areaName.trim() }); toast('服务区已创建'); orgForm.value.areaName = ''; loadBase() }
  catch (e) { toast(errMsg(e, '创建失败'), 'err') }
}
async function createStore() {
  const f = orgForm.value
  if (!f.storeAreaId || !f.storeCode.trim() || !f.storeName.trim()) { toast('服务区、门店编码、名称为必填', 'err'); return }
  try {
    await createStoreRequest({ areaId: f.storeAreaId, code: f.storeCode.trim(), name: f.storeName.trim(), direction: f.direction, manager: f.manager.trim() })
    toast('门店已建档'); f.storeCode = ''; f.storeName = ''; f.manager = ''; loadBase()
  } catch (e) { toast(errMsg(e, '创建失败'), 'err') }
}
async function disableStore(s: any) {
  if (!confirm(`停用门店「${s.name}」？有未结工单时会被拒绝，历史记录保留。`)) return
  try { await disableStoreRequest(s.id); toast('门店已停用'); loadBase() }
  catch (e) { toast(errMsg(e, '停用失败'), 'err') }
}
const showUser = ref(false); const userBusy = ref(false); const userErr = ref(''); const userForm = ref<any>({})
function openUser() {
  userErr.value = ''
  userForm.value = { username: '', displayName: '', password: '', role: 'STORE', regionId: '', storeId: '', storeIds: [] as number[] }
  showUser.value = true
}
async function submitUser() {
  const f = userForm.value; userErr.value = ''
  if (!f.username.trim() || !f.displayName.trim() || f.password.length < 8) {
    userErr.value = '账号、姓名必填，初始密码至少 8 位（首次登录须改密）'; return
  }
  if (f.role === 'REGULATOR' && !f.regionId) { userErr.value = '监管员须绑定片区'; return }
  if (f.role === 'STORE' && !f.storeId) { userErr.value = '经办人须绑定门店'; return }
  if (f.role === 'INSPECTOR' && !f.storeIds.length) { userErr.value = '巡检员须至少分配一家门店'; return }
  userBusy.value = true
  try {
    await createUser({
      username: f.username.trim(), displayName: f.displayName.trim(), password: f.password,
      role: f.role, regionId: f.regionId || null, storeId: f.storeId || null, storeIds: f.storeIds,
    })
    toast('账号已创建'); showUser.value = false; loadUsers()
  } catch (e) { userErr.value = errMsg(e, '创建失败') } finally { userBusy.value = false }
}
async function toggleUser(u: any) {
  const disabling = u.status !== 'DISABLED'
  if (disabling && !confirm(`停用账号「${u.displayName}」？其会话将失效。`)) return
  try {
    await setUserEnabled(u.id, !disabling)
    toast(disabling ? '账号已停用' : '账号已启用'); loadUsers()
  } catch (e) { toast(errMsg(e, '操作失败'), 'err') }
}

// ---------- 档案问题反馈 ----------
const feedbacks = ref<any[]>([]); const fbLoading = ref(false); const fbErr = ref('')
async function loadFeedbacks() {
  fbLoading.value = true; fbErr.value = ''
  try { feedbacks.value = await fetchFeedbacks() }
  catch (e) { fbErr.value = errMsg(e, '加载失败') } finally { fbLoading.value = false }
}
</script>

<template>
  <div class="page-head"><div class="grow"><h1>规则与档案</h1>
    <p class="sub">参考价版本、商品档案、监管清单{{ isAdmin ? '、组织与账号' : '' }}。</p></div></div>

  <div class="tabs" role="tablist">
    <button :class="{ on: tab === 'rules' }" @click="switchTab('rules')">参考价规则</button>
    <button :class="{ on: tab === 'skus' }" @click="switchTab('skus')">商品档案</button>
    <button :class="{ on: tab === 'list' }" @click="switchTab('list')">监管清单</button>
    <button :class="{ on: tab === 'feedbacks' }" @click="switchTab('feedbacks')">档案问题反馈</button>
    <button v-if="isAdmin" :class="{ on: tab === 'org' }" @click="switchTab('org')">组织与账号</button>
  </div>

  <!-- 参考价 -->
  <template v-if="tab === 'rules'">
    <div class="filters">
      <div class="field"><label>片区</label>
        <select v-model="ruleRegion" class="input" @change="loadRules">
          <option value="">全部片区</option>
          <option v-for="r in tree" :key="r.id" :value="r.id">{{ r.name }}</option></select></div>
      <div class="field grow"><label>商品</label>
        <select v-model="ruleSku" class="input" @change="loadRules">
          <option value="">全部商品</option>
          <option v-for="s in skus" :key="s.id" :value="s.id">{{ s.name }} · {{ s.brand }} {{ s.spec }} / {{ s.unit }}</option></select></div>
      <button class="btn primary" @click="openRule"><Plus :size="16" />发布参考价</button>
    </div>
    <div class="table-wrap">
      <StateBlock v-if="rulesLoading" kind="loading" />
      <StateBlock v-else-if="rulesErr" kind="error" :desc="rulesErr" @retry="loadRules" />
      <StateBlock v-else-if="!rules.length" kind="empty" title="暂无参考价版本"
        desc="缺少有效版本时报送进入「待补基准」，不会显示为正常。" />
      <table v-else>
        <thead><tr><th>片区 / 商品</th><th class="right">参考价</th><th class="right">允许上浮</th><th>来源</th><th>采样</th><th>有效期</th><th>状态</th></tr></thead>
        <tbody>
          <tr v-for="r in rules" :key="r.id">
            <td><div class="main-line">{{ r.skuName }}</div>
              <div class="sub-line">{{ r.regionName }} · {{ r.spec }} / {{ r.unit }} · {{ r.skuCode }}</div></td>
            <td class="right num">{{ fmtMoney(r.referencePrice) }}</td>
            <td class="right num">{{ fmtPct(r.upliftRatio != null ? r.upliftRatio * 100 : null) }}</td>
            <td>{{ r.source }}</td><td class="num">{{ r.sampledOn }}</td>
            <td class="num">{{ fmtTime(r.validFrom) }} 至 {{ fmtTime(r.validTo) }}</td>
            <td><span class="status" :class="r.status === 'ACTIVE' ? 'ok' : 'muted'">{{ r.status === 'ACTIVE' ? '生效中' : r.status || '—' }}</span></td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>

  <!-- SKU -->
  <template v-else-if="tab === 'skus'">
    <div class="filters">
      <div class="field grow"><label>搜索</label>
        <div style="position:relative">
          <Search :size="16" style="position:absolute;left:11px;top:11px;color:var(--faint)" />
          <input v-model="skuKeyword" class="input" style="padding-left:34px" placeholder="品名 / 编码 / 条码" @keyup.enter="loadSkus" />
        </div></div>
      <button class="btn" @click="loadSkus">查询</button>
      <button class="btn primary" @click="openSku()"><Plus :size="16" />新增商品</button>
    </div>
    <div class="table-wrap">
      <StateBlock v-if="skuLoading" kind="loading" />
      <StateBlock v-else-if="skuErr" kind="error" :desc="skuErr" @retry="loadSkus" />
      <StateBlock v-else-if="!skus.length" kind="empty" title="暂无商品档案" />
      <table v-else>
        <thead><tr><th>商品</th><th>编码</th><th>规格 / 单位</th><th>分类</th><th>条码</th><th></th></tr></thead>
        <tbody>
          <tr v-for="s in skus" :key="s.id">
            <td><div class="main-line">{{ s.name }}</div><div class="sub-line">{{ s.brand }}</div></td>
            <td class="num">{{ s.code }}</td>
            <td>{{ s.spec }}<span v-if="s.packQty > 1"> × {{ s.packQty }}</span> / {{ s.unit }}</td>
            <td>{{ s.category || '—' }}</td><td class="num">{{ s.barcode || '—' }}</td>
            <td class="right"><button class="btn sm ghost" @click="openSku(s)">编辑</button></td>
          </tr>
        </tbody>
      </table>
    </div>
    <p class="muted small" style="margin-top:12px">每个独立计价的规格对应一个 SKU；已有业务记录的规格与计价单位不可原地改写，需另建 SKU。</p>
  </template>

  <!-- 监管清单 -->
  <template v-else-if="tab === 'list'">
    <div class="filters">
      <div class="field grow"><label>门店</label>
        <select v-model="listStore" class="input" @change="loadList">
          <option value="">全部</option>
          <option v-for="s in stores" :key="s.id" :value="s.id">{{ s.areaName }} · {{ s.directionLabel }} · {{ s.name }}</option></select></div>
      <button class="btn primary" @click="openList"><Plus :size="16" />新增清单</button>
    </div>
    <div class="table-wrap">
      <StateBlock v-if="listLoading" kind="loading" />
      <StateBlock v-else-if="listErr" kind="error" :desc="listErr" @retry="loadList" />
      <StateBlock v-else-if="!listItems.length" kind="empty" title="暂无监管清单"
        desc="清单决定每日报送任务的生成范围。" />
      <table v-else>
        <thead><tr><th>门店</th><th>商品</th><th>有效期</th><th></th></tr></thead>
        <tbody>
          <tr v-for="i in listItems" :key="i.id">
            <td class="main-line">{{ i.storeName }}</td>
            <td><div class="main-line">{{ i.skuName }}</div><div class="sub-line">{{ i.spec }} / {{ i.unit }} · {{ i.skuCode }}</div></td>
            <td class="num">{{ i.validFrom }} 至 {{ i.validTo || '长期' }}</td>
            <td class="right"><button class="btn sm danger" @click="stopList(i)">停用</button></td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>

  <!-- 档案反馈 -->
  <template v-else-if="tab === 'feedbacks'">
    <div class="table-wrap">
      <StateBlock v-if="fbLoading" kind="loading" />
      <StateBlock v-else-if="fbErr" kind="error" :desc="fbErr" @retry="loadFeedbacks" />
      <StateBlock v-else-if="!feedbacks.length" kind="empty" title="暂无档案问题反馈"
        desc="门店发现规格有误时在此反馈，核对后调整后续清单。" />
      <table v-else>
        <thead><tr><th>门店 / 商品</th><th>实物规格</th><th>说明</th><th>反馈人 / 时间</th></tr></thead>
        <tbody>
          <tr v-for="f in feedbacks" :key="f.id">
            <td><div class="main-line">{{ f.storeName }}</div><div class="sub-line">{{ f.skuName }} {{ f.spec }}</div></td>
            <td>{{ f.actualSpec }}</td><td>{{ f.note || '—' }}</td>
            <td>{{ f.reporterName || '—' }}<div class="sub-line">{{ fmtTime(f.createdAt) }}</div></td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>

  <!-- 组织与账号 -->
  <template v-else-if="tab === 'org' && isAdmin">
    <div class="section-head"><h2>组织结构</h2></div>
    <div class="card card-pad" style="margin-bottom:20px">
      <StateBlock v-if="!tree.length" kind="empty" title="暂无组织" desc="先创建片区，再建服务区与门店。" />
      <div v-for="r in tree" :key="r.id" style="margin-bottom:16px">
        <b>{{ r.name }}</b>
        <div v-for="a in r.areas" :key="a.id" style="margin:8px 0 0 16px">
          <span class="muted">{{ a.name }}</span>
          <div class="table-wrap" style="margin-top:8px"><table>
            <thead><tr><th>门店</th><th>编码</th><th>方向</th><th>负责人</th><th>状态</th><th></th></tr></thead>
            <tbody>
              <tr v-for="s in a.stores" :key="s.id">
                <td class="main-line">{{ s.name }}</td><td class="num">{{ s.code }}</td>
                <td>{{ s.directionLabel }}</td><td>{{ s.manager || '—' }}</td>
                <td><span class="status" :class="s.status === 'DISABLED' ? 'muted' : 'ok'">{{ s.status === 'DISABLED' ? '已停用' : '营业中' }}</span></td>
                <td class="right"><button v-if="s.status !== 'DISABLED'" class="btn sm danger" @click="disableStore(s)">停用</button></td>
              </tr>
              <tr v-if="!a.stores?.length"><td colspan="6" class="muted">该服务区暂无门店</td></tr>
            </tbody></table></div>
        </div>
      </div>
      <div class="form-grid" style="margin-top:8px">
        <div class="field"><label>新建片区</label>
          <div style="display:flex;gap:8px"><input v-model="orgForm.regionName" class="input" placeholder="片区名称" />
            <button class="btn" @click="createRegion">创建</button></div></div>
        <div class="field"><label>新建服务区</label>
          <div style="display:flex;gap:8px">
            <select v-model="orgForm.areaRegionId" class="input"><option value="" disabled>所属片区</option>
              <option v-for="r in tree" :key="r.id" :value="r.id">{{ r.name }}</option></select>
            <input v-model="orgForm.areaName" class="input" placeholder="服务区名称" />
            <button class="btn" @click="createArea">创建</button></div></div>
      </div>
      <div class="form-grid" style="margin-top:16px">
        <div class="field"><label>新建门店 · 服务区</label>
          <select v-model="orgForm.storeAreaId" class="input"><option value="" disabled>选择服务区</option>
            <template v-for="r in tree" :key="r.id">
              <option v-for="a in r.areas" :key="a.id" :value="a.id">{{ r.name }} · {{ a.name }}</option>
            </template></select></div>
        <div class="field"><label>门店编码（全局唯一）</label><input v-model="orgForm.storeCode" class="input" /></div>
        <div class="field"><label>门店名称</label><input v-model="orgForm.storeName" class="input" placeholder="如：临江北向店" /></div>
        <div class="field"><label>方向</label>
          <select v-model="orgForm.direction" class="input">
            <option value="NORTH">北向</option><option value="SOUTH">南向</option>
            <option value="EAST">东向</option><option value="WEST">西向</option></select></div>
        <div class="field"><label>负责人</label><input v-model="orgForm.manager" class="input" /></div>
        <div class="field"><label>&nbsp;</label><button class="btn primary" @click="createStore">建档门店</button></div>
      </div>
    </div>

    <div class="section-head"><h2>账号</h2><div class="spacer" />
      <button class="btn primary" @click="openUser"><Plus :size="16" />创建账号</button></div>
    <div class="table-wrap">
      <StateBlock v-if="usersLoading" kind="loading" />
      <StateBlock v-else-if="usersErr" kind="error" :desc="usersErr" @retry="loadUsers" />
      <StateBlock v-else-if="!users.length" kind="empty" title="暂无账号" />
      <table v-else>
        <thead><tr><th>姓名 / 账号</th><th>角色</th><th>范围</th><th>状态</th><th></th></tr></thead>
        <tbody>
          <tr v-for="u in users" :key="u.id">
            <td><div class="main-line">{{ u.displayName }}</div><div class="sub-line">{{ u.username }}</div></td>
            <td>{{ ROLE_LABEL[u.role] || u.role }}</td>
            <td>{{ u.storeName || u.regionName || (u.storeIds?.length ? `${u.storeIds.length} 家门店` : '—') }}</td>
            <td><span class="status" :class="u.status === 'DISABLED' ? 'muted' : 'ok'">{{ u.status === 'DISABLED' ? '已停用' : '正常' }}</span>
              <div v-if="u.mustChangePassword" class="sub-line">待首次改密</div></td>
            <td class="right"><button class="btn sm" :class="{ danger: u.status !== 'DISABLED' }" @click="toggleUser(u)">
              {{ u.status === 'DISABLED' ? '启用' : '停用' }}</button></td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>

  <!-- 发布参考价 -->
  <div v-if="showRule" class="overlay" @click.self="showRule = false">
    <div class="modal wide" role="dialog" aria-label="发布参考价">
      <div class="modal-head"><div><h2>发布参考价</h2>
        <div class="sub">发布后生成只读版本，并自动重算该片区待补基准记录。</div></div>
        <div class="spacer" /><button class="icon-btn" aria-label="关闭" @click="showRule = false"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitRule">
        <div class="form-grid">
          <div class="field"><label>片区</label>
            <select v-model="ruleForm.regionId" class="input">
              <option v-for="r in tree" :key="r.id" :value="r.id">{{ r.name }}</option></select></div>
          <div class="field"><label>商品（SKU）</label>
            <select v-model="ruleForm.skuId" class="input"><option value="" disabled>选择商品</option>
              <option v-for="s in skus" :key="s.id" :value="s.id">{{ s.name }} · {{ s.brand }} {{ s.spec }} / {{ s.unit }}</option></select></div>
          <div class="field"><label>普通单件参考价（元）</label>
            <input v-model="ruleForm.referencePrice" class="input num" inputmode="decimal" placeholder="如 2.00" /></div>
          <div class="field"><label>允许上浮比例（%）</label>
            <input v-model="ruleForm.upliftPct" class="input num" inputmode="decimal" placeholder="如 20" /></div>
          <div class="field"><label>来源门店 / 采价渠道</label>
            <input v-model="ruleForm.source" class="input" placeholder="如：片区对照超市采价" /></div>
          <div class="field"><label>采样日期</label>
            <input v-model="ruleForm.sampledOn" type="date" class="input" /></div>
          <div class="field"><label>有效期起（含）</label>
            <input v-model="ruleForm.validFrom" type="datetime-local" class="input" /></div>
          <div class="field"><label>有效期止（不含）</label>
            <input v-model="ruleForm.validTo" type="datetime-local" class="input" /></div>
        </div>
        <div class="banner" :class="rulePreview.conflicts.length ? 'danger' : ''" style="margin:0">
          覆盖门店 {{ rulePreview.covered.length }} 家{{ rulePreview.covered.length ? '：' + rulePreview.covered.map((s) => s.name).join('、') : '' }}；
          有效期 {{ fmtTime(ruleForm.validFrom) }} 至 {{ fmtTime(ruleForm.validTo) }}。
          <template v-if="rulePreview.conflicts.length">
            与已有 {{ rulePreview.conflicts.length }} 个版本时段重叠（{{ rulePreview.conflicts.map((c) => `${fmtTime(c.validFrom)} 至 ${fmtTime(c.validTo)}`).join('；') }}），请衔接起止时间。
          </template>
        </div>
        <PhotoUpload v-model="ruleForm.attachmentIds" label="佐证附件（采价价签照片，选填）" />
        <div v-if="ruleErr" class="banner danger" style="margin:0" role="alert">{{ ruleErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="showRule = false">取消</button>
          <button class="btn primary" :disabled="ruleBusy">{{ ruleBusy ? '发布中…' : '确认发布' }}</button>
        </div>
      </form>
    </div>
  </div>

  <!-- SKU 编辑 -->
  <div v-if="showSku" class="overlay" @click.self="showSku = false">
    <div class="modal" role="dialog" aria-label="商品档案">
      <div class="modal-head"><h2>{{ skuForm.id ? '编辑商品' : '新增商品' }}</h2><div class="spacer" />
        <button class="icon-btn" aria-label="关闭" @click="showSku = false"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitSku">
        <div class="form-grid">
          <div class="field"><label>商品编码</label><input v-model="skuForm.code" class="input" :disabled="!!skuForm.id" /></div>
          <div class="field"><label>品名</label><input v-model="skuForm.name" class="input" placeholder="如：饮用天然水" /></div>
          <div class="field"><label>品牌</label><input v-model="skuForm.brand" class="input" /></div>
          <div class="field"><label>规格</label><input v-model="skuForm.spec" class="input" placeholder="如：550mL" /></div>
          <div class="field"><label>包装数量</label><input v-model="skuForm.packQty" class="input num" inputmode="numeric" /></div>
          <div class="field"><label>计价单位</label><input v-model="skuForm.unit" class="input" placeholder="瓶 / 袋 / 盒" /></div>
          <div class="field"><label>分类</label><input v-model="skuForm.category" class="input" placeholder="如：饮料" /></div>
          <div class="field"><label>条码（选填，填后须唯一）</label><input v-model="skuForm.barcode" class="input num" /></div>
        </div>
        <div v-if="skuFormErr" class="banner danger" style="margin:0">{{ skuFormErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="showSku = false">取消</button>
          <button class="btn primary" :disabled="skuBusy">{{ skuBusy ? '保存中…' : '保存' }}</button>
        </div>
      </form>
    </div>
  </div>

  <!-- 新增清单 -->
  <div v-if="showList" class="overlay" @click.self="showList = false">
    <div class="modal" role="dialog" aria-label="新增监管清单">
      <div class="modal-head"><h2>新增监管清单</h2><div class="spacer" />
        <button class="icon-btn" aria-label="关闭" @click="showList = false"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitList">
        <div class="field"><label>门店</label>
          <select v-model="listForm.storeId" class="input">
            <option v-for="s in stores" :key="s.id" :value="s.id">{{ s.areaName }} · {{ s.directionLabel }} · {{ s.name }}</option></select></div>
        <div class="field"><label>商品（SKU）</label>
          <select v-model="listForm.skuId" class="input"><option value="" disabled>选择商品</option>
            <option v-for="s in skus" :key="s.id" :value="s.id">{{ s.name }} · {{ s.brand }} {{ s.spec }} / {{ s.unit }}</option></select></div>
        <div class="form-grid">
          <div class="field"><label>起始日期</label><input v-model="listForm.validFrom" type="date" class="input" /></div>
          <div class="field"><label>结束日期（空=长期）</label><input v-model="listForm.validTo" type="date" class="input" /></div>
        </div>
        <p class="muted small" style="margin:0">同店同 SKU 有效日期不得重叠；清单变更从下一业务日生效。</p>
        <div v-if="listFormErr" class="banner danger" style="margin:0">{{ listFormErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="showList = false">取消</button>
          <button class="btn primary" :disabled="listBusy">{{ listBusy ? '保存中…' : '保存' }}</button>
        </div>
      </form>
    </div>
  </div>

  <!-- 创建账号 -->
  <div v-if="showUser" class="overlay" @click.self="showUser = false">
    <div class="modal" role="dialog" aria-label="创建账号">
      <div class="modal-head"><h2>创建账号</h2><div class="spacer" />
        <button class="icon-btn" aria-label="关闭" @click="showUser = false"><X :size="18" /></button></div>
      <form class="modal-body" @submit.prevent="submitUser">
        <div class="form-grid">
          <div class="field"><label>账号</label><input v-model="userForm.username" class="input" /></div>
          <div class="field"><label>姓名</label><input v-model="userForm.displayName" class="input" /></div>
          <div class="field"><label>初始密码（≥8 位）</label><input v-model="userForm.password" type="text" class="input" /></div>
          <div class="field"><label>角色</label>
            <select v-model="userForm.role" class="input">
              <option value="REGULATOR">片区监管员</option><option value="STORE">门店经办人</option>
              <option value="INSPECTOR">巡检员</option><option value="ADMIN">系统管理员</option></select></div>
          <div v-if="userForm.role === 'REGULATOR'" class="field"><label>绑定片区</label>
            <select v-model="userForm.regionId" class="input"><option value="" disabled>选择片区</option>
              <option v-for="r in tree" :key="r.id" :value="r.id">{{ r.name }}</option></select></div>
          <div v-if="userForm.role === 'STORE'" class="field"><label>绑定门店</label>
            <select v-model="userForm.storeId" class="input"><option value="" disabled>选择门店</option>
              <option v-for="s in stores" :key="s.id" :value="s.id">{{ s.areaName }} · {{ s.directionLabel }} · {{ s.name }}</option></select></div>
        </div>
        <div v-if="userForm.role === 'INSPECTOR'" class="field"><label>分配门店（可多选）</label>
          <label v-for="s in stores" :key="s.id" style="display:flex;gap:8px;align-items:center;font-size:13.5px;color:var(--text);font-weight:400">
            <input type="checkbox" :value="s.id" v-model="userForm.storeIds" style="width:16px;height:16px;accent-color:var(--accent)" />
            {{ s.areaName }} · {{ s.directionLabel }} · {{ s.name }}</label></div>
        <div v-if="userErr" class="banner danger" style="margin:0">{{ userErr }}</div>
        <div class="modal-foot" style="border:none;padding:0">
          <button type="button" class="btn ghost" @click="showUser = false">取消</button>
          <button class="btn primary" :disabled="userBusy">{{ userBusy ? '创建中…' : '创建' }}</button>
        </div>
      </form>
    </div>
  </div>
</template>
