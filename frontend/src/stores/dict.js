import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { getAllDicts } from '@/api/dict'

/**
 * 字典 Store
 *
 * 唯一数据来源：GET /api/dict/all（后端 DictController → DictRegistry → 枚举）。
 * 前端不保留任何字典常量副本，避免「后端改了枚举、前端还用旧快照」的隐性不一致。
 *
 * 生命周期：
 *   - 路由守卫在进入受保护页面前 await load()，保证首屏渲染时字典已就绪；
 *   - 接口失败不阻塞跳转：status 置 error，由布局层提示并支持重试；
 *   - 未登录（含令牌失效跳转）时守卫调用 reset()，防止换账号后复用上一会话数据。
 *
 * 刷新失败时保留上一次成功的数据（而非清空），避免一次网络抖动让整页标签退化成数字。
 */
export const useDictStore = defineStore('dict', () => {
  /** @type {import('vue').Ref<Record<string, Array<{code: number|string, label: string}>>>} */
  const dicts = ref({})

  /** 'idle' | 'loading' | 'ready' | 'error' */
  const status = ref('idle')
  const error = ref('')
  /** 最近一次成功同步的时间戳 */
  const syncedAt = ref(0)

  /** 同一时刻只允许一个请求在途 */
  let inflight = null
  /** 代次：reset() 后自增，用于丢弃跨会话的迟到响应 */
  let generation = 0

  const ready = computed(() => status.value === 'ready')
  const loading = computed(() => status.value === 'loading')
  const failed = computed(() => status.value === 'error')

  /** 字典项总数，用于界面展示同步结果 */
  const count = computed(() =>
    Object.values(dicts.value).reduce((acc, items) => acc + (items?.length || 0), 0)
  )

  /**
   * 拉取全量字典。
   * 永不 reject —— 失败以 status='error' 表达，路由守卫可直接 await 而无需额外捕获。
   * @param {boolean} force 强制刷新（忽略已就绪状态）
   * @returns {Promise<Record<string, Array<{code: number|string, label: string}>>>}
   */
  function load(force = false) {
    if (!force && status.value === 'ready') return Promise.resolve(dicts.value)
    if (inflight) return inflight

    const gen = generation
    status.value = 'loading'
    error.value = ''

    inflight = getAllDicts()
      .then((data) => {
        if (gen !== generation) return dicts.value
        if (!data || typeof data !== 'object' || Object.keys(data).length === 0) {
          throw new Error('后端返回的字典为空')
        }
        dicts.value = data
        status.value = 'ready'
        syncedAt.value = Date.now()
        return dicts.value
      })
      .catch((e) => {
        if (gen !== generation) return dicts.value
        // 保留上一次成功的数据，仅标记失败态，避免整页标签退化
        status.value = 'error'
        error.value = e?.message || '字典加载失败'
        return dicts.value
      })
      .finally(() => {
        if (gen === generation) inflight = null
      })

    return inflight
  }

  /** 未就绪时加载；已就绪直接返回（布局挂载、页面 onMounted 可安全重复调用） */
  function ensure() {
    return ready.value ? Promise.resolve(dicts.value) : load()
  }

  /** 清空字典：退出登录、令牌失效、切换账号时调用 */
  function reset() {
    generation += 1
    inflight = null
    dicts.value = {}
    status.value = 'idle'
    error.value = ''
    syncedAt.value = 0
  }

  /**
   * 取字典选项
   * @param {string} name 枚举简名，如 ClaimStatus
   */
  function options(name) {
    return dicts.value[name] || []
  }

  /**
   * 取单项
   * @param {string} name
   * @param {number|string} code
   */
  function findOption(name, code) {
    if (code === null || code === undefined || code === '') return null
    return options(name).find((item) => String(item.code) === String(code)) || null
  }

  /**
   * 取标签文案：未命中时回退为原值，字典缺失时仍能看出数据本身
   * @param {string} name
   * @param {number|string} code
   * @param {string} fallback 空值时展示的占位
   */
  function label(name, code, fallback = '-') {
    if (code === null || code === undefined || code === '') return fallback
    const option = findOption(name, code)
    return option ? option.label : String(code)
  }

  return {
    dicts,
    status,
    error,
    syncedAt,
    ready,
    loading,
    failed,
    count,
    load,
    ensure,
    reset,
    options,
    findOption,
    label
  }
})
