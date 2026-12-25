import request from './request'

/**
 * 字典接口（后端 DictController：/api/dict/**）
 *
 * 字典不落库，全部由后端枚举导出（30 个字典 / 121 项），前端不保存任何副本，
 * 统一由 stores/dict 在登录后拉取全量并常驻内存，渲染时直接取 store 中的值。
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
