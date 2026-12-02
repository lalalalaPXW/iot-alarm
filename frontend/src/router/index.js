import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

/**
 * meta.auth  = 'guest' 公开 | 'user' 需登录 | 'admin' 需管理员
 */
const routes = [
  { path: '/', name: 'hero', component: () => import('@/pages/HeroPage.vue'), meta: { auth: 'guest' } },
  { path: '/login', name: 'login', component: () => import('@/pages/LoginPage.vue'), meta: { auth: 'guest' } },
  {
    path: '/dashboard',
    name: 'dashboard',
    component: () => import('@/pages/DashboardPage.vue'),
    meta: { auth: 'guest' },
  },
  { path: '/agent', name: 'agent', component: () => import('@/pages/AgentPage.vue'), meta: { auth: 'user' } },
  {
    path: '/reports',
    name: 'reports',
    component: () => import('@/pages/ReportPage.vue'),
    meta: { auth: 'user' },
  },
  {
    path: '/alarms',
    name: 'alarms',
    component: () => import('@/pages/AlarmPage.vue'),
    meta: { auth: 'user' },
  },
  {
    path: '/admin/devices',
    name: 'admin-devices',
    component: () => import('@/pages/DeviceAdminPage.vue'),
    meta: { auth: 'admin' },
  },
  {
    path: '/admin/audit',
    name: 'admin-audit',
    component: () => import('@/pages/AuditPage.vue'),
    meta: { auth: 'admin' },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/pages/NotFoundPage.vue'),
    meta: { auth: 'guest' },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  const need = to.meta.auth || 'guest'
  if (need === 'guest') return true

  const store = useUserStore()
  await store.ensureLoaded()

  if (!store.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (need === 'admin' && !store.isAdmin) {
    return { path: '/dashboard' }
  }
  return true
})

export default router
