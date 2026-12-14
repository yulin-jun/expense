import request from './request'

/**
 * 审批中心接口（对应 flow_node / approval_record 两张表 + expense_claim 状态机）
 * 状态：后端尚未提供 ApprovalController，以下为约定契约。
 */

/**
 * 待我审批
 * @param {object} params
 * @param {number} [params.pageNum=1]
 * @param {number} [params.pageSize=10]
 * @param {number} [params.claimType]
 * @param {number} [params.riskLevel] 1低 2中 3高
 */
export function pageTodo(params) {
  return request.get('/approval/todo/page', { params })
}

/**
 * 我已审批（含同意/驳回历史）
 * @param {object} params
 */
export function pageDone(params) {
  return request.get('/approval/done/page', { params })
}

/**
 * 审批通过
 * @param {number} claimId
 * @param {{ opinion?: string }} data
 */
export function approve(claimId, data = {}) {
  return request.post(`/approval/${claimId}/approve`, data)
}

/**
 * 审批驳回
 * @param {number} claimId
 * @param {{ opinion: string }} data 驳回意见必填
 */
export function reject(claimId, data) {
  return request.post(`/approval/${claimId}/reject`, data)
}

/**
 * 审批流转记录
 * @param {number} claimId
 */
export function getApprovalTrail(claimId) {
  return request.get(`/approval/${claimId}/trail`)
}
