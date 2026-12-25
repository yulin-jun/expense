import request from './request'

/**
 * 报销单接口（对应 expense_claim / expense_item 两张表）
 *
 * 状态：后端尚未提供 ClaimController，以下路径为按现有表结构的约定契约，
 * 接口就绪后本文件无需改动，页面层已按「失败即降级提示」处理。
 */

/**
 * 我的报销 / 报销单分页
 * @param {object} params
 * @param {number} [params.pageNum=1]
 * @param {number} [params.pageSize=10]
 * @param {string} [params.claimNo] 报销单号（模糊）
 * @param {number} [params.status] 单据状态，见字典 ClaimStatus
 * @param {number} [params.claimType] 报销类型，见字典 ClaimType
 * @param {number} [params.companyId] 归属公司
 * @param {string} [params.startDate] 提交起始日 yyyy-MM-dd
 * @param {string} [params.endDate] 提交截止日 yyyy-MM-dd
 * @returns {Promise<{ total: number, records: Array<object> }>}
 */
export function pageClaims(params) {
  return request.get('/claim/page', { params })
}

/**
 * 报销单详情（含费用明细与关联发票列表）
 * @param {number} id
 */
export function getClaim(id) {
  return request.get(`/claim/${id}`)
}

/**
 * 新建报销单（草稿）
 * @param {object} data 主表字段 + items 明细数组 + invoiceIds 关联发票ID数组
 */
export function createClaim(data) {
  return request.post('/claim', data)
}

/**
 * 修改报销单（仅草稿/已驳回可改）
 * @param {number} id
 * @param {object} data
 */
export function updateClaim(id, data) {
  return request.put(`/claim/${id}`, data)
}

/**
 * 提交审批：草稿(0) -> 待审批(3)
 * 后端会等待关联发票异步识别完成（最长约 20 秒）并校验发票，超时时间放宽
 * @param {number} id
 */
export function submitClaim(id) {
  return request.post(`/claim/${id}/submit`, null, { timeout: 60000 })
}

/**
 * 撤回提交：待审批(3) -> 草稿(0)，撤回后可修改并重新提交
 * @param {number} id
 */
export function withdrawClaim(id) {
  return request.post(`/claim/${id}/withdraw`)
}

/**
 * 作废（任何非支付态 -> 已作废 8）
 * @param {number} id
 * @param {string} [reason]
 */
export function voidClaim(id, reason = '') {
  return request.post(`/claim/${id}/void`, { reason })
}

/**
 * 逻辑删除（data_delete_flag = 1）
 * @param {number} id
 */
export function deleteClaim(id) {
  return request.delete(`/claim/${id}`)
}

