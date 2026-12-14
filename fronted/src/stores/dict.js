import { defineStore } from 'pinia'
import { ref } from 'vue'

import { getAllDicts } from '@/api/dict'
import FALLBACK_DICTS from '@/constants/dict'

/**
 * 字典 Store
 *
 * 两级数据源：
 *   1) constants/dict.js —— 由后端枚举自动导出的兜底常量，保证首屏与接口故障时不白屏；
 *   2) GET /dict/all —— 运行时唯一事实来源，成功后整体覆盖兜底值。
 *
 * 不做 localStorage 持久化：字典仅 121 项、接口开销极小，而持久化会带来
 * 「后端加了枚举但前端仍旧缓存」的隐性不一致，收益低于风险。
 */
export const useDictStore = defineStore('dict', () => {
  const dicts = ref({ ...FALLBACK_DICTS })
  /** 'fallback' | 'remote'，用于界面上提示字典是否已与后端同步 */
  const source = ref('fallback')
  const loading = ref(false)

  let inflight = null

  /**
   * 拉取全量字典（并发调用会复用同一个请求）
   * @param {boolean} force 强制刷新
   */
  function load(force = false) {
    if (!force && source.value === 'remote') return Promise.resolve(dicts.value)
    if (inflight) return inflight

    loading.value = true

    inflight = getAllDicts()
      .then((data) => {
        if (data && typeof data === 'object' && Object.keys(data).length > 0) {
          dicts.value = data
          source.value = 'remote'
        }
        return dicts.value
      })
      .catch(() => {
        // 接口不可用时静默降级到兜底常量，由页面自身的错误提示暴露问题
        source.value = 'fallback'
        return dicts.value
      })
      .finally(() => {
        loading.value = false
        inflight = null
      })

    return inflight
  }

  /**
   * 取字典选项
   * @param {string} name 枚举简名，如 ClaimStatus
   * @returns {Array<{ code: number|string, label: string }>}
   */
  function options(name) {
    return dicts.value[name] || FALLBACK_DICTS[name] || []
  }

  /**
   * 取某项
   * @param {string} name
   * @param {number|string} code
   */
  function findOption(name, code) {
    if (code === null || code === undefined || code === '') return null
    return options(name).find((item) => String(item.code) === String(code)) || null
  }

  /**
   * 取标签文案，未命中时回退为原值
   * @param {string} name
   * @param {number|string} code
   * @param {string} fallback
   */
  function label(name, code, fallback = '-') {
    if (code === null || code === undefined || code === '') return fallback
    const option = findOption(name, code)
    return option ? option.label : String(code)
  }

  return {
    dicts,
    source,
    loading,
    load,
    options,
    findOption,
    label
  }
})
