import request from './request'

/**
 * 字典接口（后端 DictController：/dict/**）
 *
 * 字典不落库，全部由后端枚举导出，共 30 个字典 / 121 项，体积很小，
 * 建议应用启动时一次性拉取并持久化缓存，后续渲染不再请求。
 */

/**
 * 全量字典
 * @returns {Promise<Record<string, Array<{ code: number|string, label: string }>>>}
 *   形如 { ClaimStatus: [{ code: 0, label: '草稿' }, ...], ... }
 */
export function getAllDicts() {
  return request.get('/dict/all')
}

/**
 * 单个字典（排查拼写错误时使用）
 * @param {string} name 枚举简名，如 ClaimStatus
 */
export function getDict(name) {
  return request.get(`/dict/${name}`)
}
