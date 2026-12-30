import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import { loadMe } from './services/session'
import './style.css'

loadMe().finally(() => createApp(App).use(router).mount('#app'))
