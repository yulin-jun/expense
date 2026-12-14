import { isTokenExpired, parseJwt } from './jwt'

const TOKEN_KEY = 'expense_token'
const USER_KEY = 'expense_user'

/**
 * 写入登录令牌，同时把解析出的身份信息缓存到 localStorage，
 * 供刷新页面后立即渲染用户名，避免额外的“查询当前用户”接口。
 * @param {string} token
 */
export function setToken(token) {
  if (!token) return
  localStorage.setItem(TOKEN_KEY, token)

  const claims = parseJwt(token)
  if (claims) {
    localStorage.setItem(USER_KEY, JSON.stringify(claims))
  }
}

/** @returns {string} 令牌，未登录返回空串 */
export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

/** @returns {{ id: number, username: string } | null} */
export function getClaims() {
  const raw = localStorage.getItem(USER_KEY)
  if (raw) {
    try {
      return JSON.parse(raw)
    } catch {
      localStorage.removeItem(USER_KEY)
    }
  }

  const token = getToken()
  return token ? parseJwt(token) : null
}

/** 是否处于有效登录态（存在令牌且未过期） */
export function isLoggedIn() {
  const token = getToken()
  if (!token) return false

  if (isTokenExpired(token)) {
    clearAuth()
    return false
  }
  return true
}

/** 清除全部凭证 */
export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

/**
 * 跳转登录页（令牌失效时使用）
 * 采用整页跳转而非 router.push，确保内存中的 store 与拦截器状态彻底重置。
 */
export function redirectToLogin() {
  const { pathname, search, hash } = window.location
  const current = `${pathname}${search}${hash}`

  if (pathname === '/login') return

  const redirect = encodeURIComponent(current)
  window.location.replace(`/login?redirect=${redirect}`)
}
