import { createRouter, createWebHistory } from 'vue-router'
import { NAV, homeFor } from '../config/navigation'
import { getToken, store } from '../stores/session'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: () => import('../views/Login.vue'), meta: { public: true } },
    { path: '/workbench', component: () => import('../views/Workbench.vue') },
    { path: '/tasks', component: () => import('../views/Tasks.vue') },
    { path: '/inspections', component: () => import('../views/Inspections.vue') },
    { path: '/tickets', component: () => import('../views/Tickets.vue') },
    { path: '/tickets/:id', component: () => import('../views/TicketDetail.vue') },
    { path: '/admin', component: () => import('../views/Admin.vue') },
    { path: '/ledger', component: () => import('../views/Ledger.vue') },
    { path: '/stats', component: () => import('../views/Stats.vue') },
    { path: '/', redirect: () => homeFor(store.user?.role) },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach((to) => {
  if (!to.meta.public && !getToken()) return '/login'
  if (to.path === '/login' && getToken() && store.user) return homeFor(store.user.role)
  const nav = NAV.find((n) => n.path === to.path)
  if (nav && store.user && !(nav.roles as string[]).includes(store.user.role))
    return homeFor(store.user.role)
})

export default router
