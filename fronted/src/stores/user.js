import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { login as loginApi, register as registerApi } from '@/api/user'
import { clearAuth, getClaims, getToken, setToken } from '@/utils/auth'

/**
 * 用户会话 Store
 *
 * 令牌与身份信息的持久化由 utils/auth 直接落 localStorage（而非 pinia 持久化插件），
 * 原因是请求拦截器需要在任意时刻同步读取令牌，走 localStorage 最简单可靠；
 * store 只做这三份数据的响应式镜像。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(getToken())
  const claims = ref(getClaims())

  const isLoggedIn = computed(() => Boolean(token.value))
  const userId = computed(() => claims.value?.id ?? null)
  const username = computed(() => claims.value?.username || '')
  const displayName = computed(() => username.value || '未登录')
  const avatarText = computed(() =>
    username.value ? username.value.slice(0, 1).toUpperCase() : 'U'
  )

  /**
   * 登录并写入令牌
   * @param {{ username: string, password: string }} form
   */
  async function login(form) {
    const jwt = await loginApi(form)

    if (!jwt || typeof jwt !== 'string') {
      throw new Error('登录失败：后端未返回令牌')
    }

    setToken(jwt)
    token.value = jwt
    claims.value = getClaims()

    return claims.value
  }

  /**
   * 注册（成功后不自动登录，由页面引导去登录）
   * @param {{ username: string, password: string }} form
   */
  async function register(form) {
    return registerApi(form)
  }

  /** 退出登录：清除本地凭证并重置响应式状态 */
  function logout() {
    clearAuth()
    token.value = ''
    claims.value = null
  }

  /** 从 localStorage 重新同步（整页跳转/多标签页场景） */
  function syncFromStorage() {
    token.value = getToken()
    claims.value = getClaims()
  }

  return {
    token,
    claims,
    isLoggedIn,
    userId,
    username,
    displayName,
    avatarText,
    login,
    register,
    logout,
    syncFromStorage
  }
})
