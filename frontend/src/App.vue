<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  LayoutDashboard, ClipboardList, ScanSearch, TicketCheck, BookOpenCheck,
  TableProperties, BarChart3, Bell, Sun, Moon, LogOut, Scale,
} from 'lucide-vue-next'
import { store, unreadCount } from './stores/session'
import { toast, toggleTheme } from './stores/ui'
import { logout, markRead, loadNotices, changePassword } from './services/session'
import { errorMessage } from './services/errors'
import { NAV, homeFor } from './config/navigation'
import { ROLE_LABEL } from './config/labels'
import { fmtTime } from './utils/format'
import type { Notice } from './types/domain'

const route = useRoute(); const router = useRouter()
const ICONS: Record<string, unknown> = {
  '/workbench': LayoutDashboard, '/tasks': ClipboardList, '/inspections': ScanSearch,
  '/tickets': TicketCheck, '/admin': BookOpenCheck, '/ledger': TableProperties, '/stats': BarChart3,
}
const navItems = computed(() =>
  NAV.filter((n) => store.user && n.roles.includes(store.user.role))
    .map((n) => ({ ...n, icon: ICONS[n.path] })))
const isLogin = computed(() => route.path === '/login')
const showPop = ref(false)

watch(() => route.path, () => { showPop.value = false; if (store.user) loadNotices() })

async function openNotice(n: Notice) {
  markRead(n); showPop.value = false
  if (n.ticketId) router.push(`/tickets/${n.ticketId}`)
}
async function doLogout() { await logout(); router.push('/login') }

// 首次改密（强制）
const pw = ref({ old: '', next: '', confirm: '' })
const pwErr = ref(''); const pwBusy = ref(false)
const mustChange = computed(() => !!store.user?.mustChangePassword && !isLogin.value)
async function changePw() {
  pwErr.value = ''
  if (pw.value.next.length < 8) { pwErr.value = '新密码至少 8 位'; return }
  if (pw.value.next !== pw.value.confirm) { pwErr.value = '两次输入的新密码不一致'; return }
  pwBusy.value = true
  try {
    await changePassword(pw.value.old, pw.value.next)
    toast('密码已修改')
  } catch (e) { pwErr.value = errorMessage(e, '修改失败') }
  finally { pwBusy.value = false }
}
const scopeText = computed(() => {
  const u = store.user; if (!u) return ''
  return u.storeName || u.regionName || ROLE_LABEL[u.role]
})
</script>

<template>
  <router-view v-if="isLogin" />
  <div v-else class="layout">
    <aside class="sidebar">
      <div class="brand">
        <div class="brand-mark"><Scale :size="16" /></div>
        <div><b>价格监管</b><span>服务区超市</span></div>
      </div>
      <nav class="nav">
        <router-link v-for="n in navItems" :key="n.path" :to="n.path"
          :class="{ active: route.path.startsWith(n.path) }">
          <component :is="n.icon" :size="17" />{{ n.label }}
          <span v-if="n.path === '/tickets' && unreadCount()" class="badge">{{ unreadCount() }}</span>
        </router-link>
      </nav>
      <div class="side-foot">
        <div class="who">
          <b>{{ store.user?.displayName }}</b>
          <span>{{ ROLE_LABEL[store.user?.role || ''] }} · {{ scopeText }}</span>
        </div>
        <div class="side-actions">
          <button class="btn ghost sm" @click="toggleTheme">
            <Sun v-if="store.theme === 'dark'" :size="15" /><Moon v-else :size="15" />
            {{ store.theme === 'dark' ? '浅色' : '深色' }}
          </button>
          <button class="btn ghost sm" @click="doLogout"><LogOut :size="15" />退出</button>
        </div>
      </div>
    </aside>

    <div class="main">
      <header class="topbar">
        <router-link class="mobile-brand" :to="homeFor(store.user?.role)" style="color:var(--text)">
          <span class="brand-mark" style="width:26px;height:26px;border-radius:7px"><Scale :size="14" /></span>
          价格监管
        </router-link>
        <span class="muted small scope-text" style="display:flex;align-items:center;gap:6px;white-space:nowrap">
          {{ store.user?.displayName }} · {{ scopeText }}
        </span>
        <div class="spacer" />
        <button class="icon-btn" :aria-label="store.theme === 'dark' ? '切换浅色' : '切换深色'" @click="toggleTheme">
          <Sun v-if="store.theme === 'dark'" :size="18" /><Moon v-else :size="18" />
        </button>
        <div class="pop-wrap">
          <button class="icon-btn" aria-label="通知" @click="showPop = !showPop; loadNotices()">
            <Bell :size="18" />
            <span v-if="unreadCount()" class="dot">{{ unreadCount() }}</span>
          </button>
          <div v-if="showPop" class="pop">
            <div class="pop-head"><h2>通知</h2><div style="flex:1" />
              <span class="muted small">{{ unreadCount() ? `${unreadCount()} 条未读` : '全部已读' }}</span>
            </div>
            <div class="pop-list">
              <div v-if="!store.notices.length" class="state"><div class="t">暂无通知</div>
                <div class="d">派单、退回、办结等动态会出现在这里。</div></div>
              <button v-for="n in store.notices" :key="n.id" class="notice" :class="{ unread: !n.read }"
                @click="openNotice(n)">
                <div class="t">{{ n.title }}</div>
                <div v-if="n.content" class="c">{{ n.content }}</div>
                <div class="time">{{ fmtTime(n.createdAt) }}{{ n.ticketId ? ' · 点击查看工单' : '' }}</div>
              </button>
            </div>
          </div>
        </div>
        <button class="icon-btn" aria-label="退出登录" @click="doLogout"><LogOut :size="18" /></button>
      </header>

      <main class="content" @click="showPop = false"><router-view /></main>
    </div>

    <nav class="bottom-nav">
      <router-link v-for="n in navItems" :key="n.path" :to="n.path"
        :class="{ active: route.path.startsWith(n.path) }">
        <component :is="n.icon" :size="20" />{{ n.label }}
        <span v-if="n.path === '/tickets' && unreadCount()" class="badge">{{ unreadCount() }}</span>
      </router-link>
    </nav>

    <!-- 首次登录强制改密 -->
    <div v-if="mustChange" class="overlay">
      <div class="modal" role="dialog" aria-label="修改密码">
        <div class="modal-head"><h2>首次登录，请修改密码</h2></div>
        <form class="modal-body" @submit.prevent="changePw">
          <div class="field"><label>原密码</label>
            <input v-model="pw.old" class="input" type="password" autocomplete="current-password" required /></div>
          <div class="field"><label>新密码（至少 8 位）</label>
            <input v-model="pw.next" class="input" type="password" autocomplete="new-password" required /></div>
          <div class="field"><label>再次输入新密码</label>
            <input v-model="pw.confirm" class="input" type="password" autocomplete="new-password" required /></div>
          <div v-if="pwErr" class="banner danger" style="margin:0">{{ pwErr }}</div>
          <button class="btn primary" :disabled="pwBusy">{{ pwBusy ? '提交中…' : '确认修改' }}</button>
        </form>
      </div>
    </div>
  </div>

  <div v-if="store.toast" class="toast" :class="{ err: store.toastKind === 'err' }" role="status">{{ store.toast }}</div>
</template>
