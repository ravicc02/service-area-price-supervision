<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Scale, Sun, Moon, LoaderCircle } from 'lucide-vue-next'
import { signIn } from '../services/session'
import { errorMessage } from '../services/errors'
import { store } from '../stores/session'
import { toggleTheme } from '../stores/ui'
import { homeFor } from '../config/navigation'

const router = useRouter()
const username = ref(''); const password = ref('')
const error = ref(''); const busy = ref(false)

async function submit() {
  error.value = ''
  if (!username.value.trim() || !password.value) { error.value = '请输入账号和密码'; return }
  busy.value = true
  try {
    const user = await signIn(username.value.trim(), password.value)
    router.push(homeFor(user.role))
  } catch (e) {
    error.value = errorMessage(e, '登录失败，请重试')
  } finally { busy.value = false }
}
</script>

<template>
  <div class="login-page">
    <button class="icon-btn" style="position:fixed;top:16px;right:16px" aria-label="切换深浅色" @click="toggleTheme">
      <Sun v-if="store.theme === 'dark'" :size="18" /><Moon v-else :size="18" />
    </button>
    <div class="login-box">
      <div class="brand">
        <div class="brand-mark" style="width:36px;height:36px;border-radius:9px"><Scale :size="19" /></div>
        <div><b>服务区超市</b><span>商品价格监管系统</span></div>
      </div>
      <h1>登录</h1>
      <p class="sub">内部系统，仅限授权账号使用。</p>

      <form class="card login-card" @submit.prevent="submit">
        <div class="field">
          <label for="u">账号</label>
          <input id="u" v-model="username" class="input" autocomplete="username" placeholder="请输入账号" />
        </div>
        <div class="field">
          <label for="p">密码</label>
          <input id="p" v-model="password" class="input" type="password" autocomplete="current-password" placeholder="请输入密码" />
        </div>
        <div v-if="error" class="banner danger" style="margin:0" role="alert">{{ error }}</div>
        <button class="btn primary" style="height:42px" :disabled="busy">
          <LoaderCircle v-if="busy" :size="16" class="spin" />{{ busy ? '登录中…' : '登录' }}
        </button>
      </form>
    </div>
  </div>
</template>
