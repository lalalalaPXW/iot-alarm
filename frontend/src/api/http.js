import axios from 'axios'
import router from '@/router'

/**
 * 统一请求实例
 * 后端响应体：{ code: 0, message, data, traceId }
 *   code === 0  成功
 *   code !== 0  业务失败（HTTP 仍是 200），message 可直接展示
 *   HTTP 401    未登录 → 跳登录页
 */
const http = axios.create({
  baseURL: '',
  timeout: 15000,
  withCredentials: true,
})

/**
 * 开发开关：VITE_MOCK=1 时用本地假数据，不需要后端
 * 只在 import.meta.env.DEV 下生效，生产构建会被 tree-shake 掉
 */
if (import.meta.env.DEV && import.meta.env.VITE_MOCK === '1') {
  http.defaults.adapter = async (config) => {
    const { matchMock } = await import('./mock')
    const data = matchMock(config.url || '')
    return {
      data: { code: 0, message: 'ok', data: data ?? null, traceId: 'mock' },
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
    }
  }
}

http.interceptors.response.use(
  (res) => {
    const body = res.data
    // 非标准结构（文件流等）原样返回
    if (body == null || typeof body !== 'object' || !('code' in body)) {
      return body
    }
    if (body.code === 0) {
      return body.data
    }
    const err = new Error(body.message || '请求失败')
    err.code = body.code
    return Promise.reject(err)
  },
  async (err) => {
    const status = err.response?.status
    if (status === 401) {
      // 只有「已登录但会话失效」才踢回登录页。
      // 游客访问需要登录的接口（比如大屏顺带拉的审计）不应该被弹走。
      let logged = false
      try {
        const { useUserStore } = await import('@/stores/user')
        logged = useUserStore().isLoggedIn
      } catch {
        logged = false
      }
      if (logged && router.currentRoute.value.path !== '/login') {
        router.push('/login')
      }
      const err2 = new Error('登录已失效')
      err2.needLogin = true
      return Promise.reject(err2)
    }
    const msg =
      err.response?.data?.message ||
      (status === 403 ? '无权限' : '') ||
      err.message ||
      '网络异常'
    return Promise.reject(new Error(msg))
  },
)

export default http
