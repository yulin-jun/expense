import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { getMe, login as loginApi } from '@/api/user'
import { clearAuth, getClaims, getToken, setToken } from '@/utils/auth'

/**
 * 用户会话 Store
 *
 * 令牌与身份信息的持久化由 utils/auth 直接落 localStorage（而非 pinia 持久化插件），
 * 原因是请求拦截器需要在任意时刻同步读取令牌，走 localStorage 最简单可靠；
 * store 另持有后端返回的 profile（角色与权限标识），用于菜单和按钮权限控制。
 * 系统不开放自助注册，账号由管理员在人员管理中开通。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(getToken())
  const claims = ref(getClaims())
  /** /user/me 返回的资料 + 角色 + 权限；未加载时为 null */
  const profile = ref(null)
  const profileLoaded = ref(false)

  const isLoggedIn = computed(() => Boolean(token.value))
  const userId = computed(() => claims.value?.id ?? null)
  const username = computed(() => claims.value?.username || '')
  const realName = computed(() => profile.value?.realName || '')
  const displayName = computed(() => realName.value || username.value || '未登录')
  const avatarText = computed(() =>
    displayName.value ? displayName.value.slice(0, 1).toUpperCase() : 'U'
  )

  /** 权限标识数组，如 ['claim:list', 'user:view'] */
  const permissions = computed(() => profile.value?.permissions || [])
  /** 角色编码数组，如 ['ADMIN'] */
  const roleCodes = computed(() => (profile.value?.roles || []).map((r) => r.roleCode))
  const isAdmin = computed(() => Boolean(profile.value?.isAdmin))

  /**
   * 登录并写入令牌，随后拉取资料与权限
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
    profileLoaded.value = false
    await loadProfile(true)

    return claims.value
  }

  /**
   * 加载当前用户资料与权限；失败不抛出（401 由请求拦截器统一跳转登录）
   * @param {boolean} force 强制重新拉取
   */
  async function loadProfile(force = false) {
    if (profileLoaded.value && !force && profile.value) return profile.value
    if (!getToken()) return null

    try {
      profile.value = await getMe()
      profileLoaded.value = true
    } catch {
      profile.value = null
      profileLoaded.value = false
    }
    return profile.value
  }

  /**
   * 是否具备权限标识；未传权限码表示无需权限
   * @param {string} [code]
   */
  function hasPermission(code) {
    if (!code) return true
    return permissions.value.includes(code)
  }

  /** 退出登录：清除本地凭证并重置响应式状态 */
  function logout() {
    clearAuth()
    token.value = ''
    claims.value = null
    profile.value = null
    profileLoaded.value = false
  }

  /** 从 localStorage 重新同步（整页跳转/多标签页场景） */
  function syncFromStorage() {
    token.value = getToken()
    claims.value = getClaims()
    profile.value = null
    profileLoaded.value = false
  }

  return {
    token,
    claims,
    profile,
    profileLoaded,
    isLoggedIn,
    userId,
    username,
    realName,
    displayName,
    avatarText,
    permissions,
    roleCodes,
    isAdmin,
    login,
    loadProfile,
    hasPermission,
    logout,
    syncFromStorage
  }
})
