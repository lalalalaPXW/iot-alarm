import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as loginApi, register as registerApi, fetchMe, logout as logoutApi } from '@/api/auth'

/**
 * 当前用户
 * 后端用 HttpSession + JSESSIONID，前端只缓存用户信息，不存 token
 */
export const useUserStore = defineStore('user', () => {
  const user = ref(null)
  const loaded = ref(false) // 是否已向后端确认过一次登录态

  const isLoggedIn = computed(() => !!user.value)
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  /** 向后端确认登录态（只会真正请求一次，除非 force） */
  async function ensureLoaded(force = false) {
    if (loaded.value && !force) return user.value
    try {
      const data = await fetchMe()
      // 未登录时后端返回 data: null（不是 401）
      user.value = data || null
    } catch {
      user.value = null
    } finally {
      loaded.value = true
    }
    return user.value
  }

  async function login(payload) {
    const data = await loginApi(payload)
    user.value = data
    loaded.value = true
    return data
  }

  async function register(payload) {
    const data = await registerApi(payload)
    user.value = data
    loaded.value = true
    return data
  }

  async function logout() {
    try {
      await logoutApi()
    } finally {
      user.value = null
      loaded.value = true
    }
  }

  return { user, loaded, isLoggedIn, isAdmin, ensureLoaded, login, register, logout }
})
