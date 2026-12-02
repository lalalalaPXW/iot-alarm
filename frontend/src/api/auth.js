import http from './http'

/** 登录：成功返回 { id, username, role }，会话由后端 Cookie 维持 */
export function login(payload) {
  return http.post('/api/auth/login', payload)
}

/** 注册：{ username, password, role }，成功即登录 */
export function register(payload) {
  return http.post('/api/auth/register', payload)
}

/** 当前用户（未登录时后端返回 data: null，不是 401） */
export function fetchMe() {
  return http.get('/api/auth/me')
}

/** 登出：后端 session.invalidate() */
export function logout() {
  return http.post('/api/auth/logout')
}
