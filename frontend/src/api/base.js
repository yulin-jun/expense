import request from './request'

/**
 * 基础数据接口：费用标准 / 规则引擎
 * 对应 expense_standard、rule + rule_condition + rule_execute_log 表。
 * 公司接口见 api/system.js。
 */

/* ---------------------------- 费用标准 ---------------------------- */

/** 费用标准分页 */
export function pageStandards(params) {
  return request.get('/standard/page', { params })
}

/**
 * 按四元组匹配标准（报销类型 + 费用类型 + 职级 + 城市级别）
 * @param {{ claimType: number, expenseType: number, cityLevel: number, jobLevel?: string }} params
 */
export function matchStandard(params) {
  return request.get('/standard/match', { params })
}

/**
 * 填单阶段标准提示：按城市文本推断城市级别并匹配当前登录用户职级；无匹配返回 null
 * @param {{ claimType: number, expenseType: number, city?: string }} params
 */
export function getStandardHint(params) {
  return request.get('/standard/hint', { params })
}

/** 费用标准详情 */
export function getStandard(id) {
  return request.get(`/standard/${id}`)
}

/** 新建费用标准，返回 { id } */
export function createStandard(data) {
  return request.post('/standard', data)
}

/** 修改费用标准 */
export function updateStandard(id, data) {
  return request.put(`/standard/${id}`, data)
}

/** 删除费用标准（逻辑删除） */
export function deleteStandard(id) {
  return request.delete(`/standard/${id}`)
}

/* ---------------------------- 规则引擎 ---------------------------- */

/** 规则分页 */
export function pageRules(params) {
  return request.get('/rule/page', { params })
}

/** 规则详情（含条件表达式） */
export function getRule(id) {
  return request.get(`/rule/${id}`)
}

/** 新建规则，返回 { id } */
export function createRule(data) {
  return request.post('/rule', data)
}

/** 修改规则 */
export function updateRule(id, data) {
  return request.put(`/rule/${id}`, data)
}

/** 启用/停用规则 */
export function toggleRule(id, status) {
  return request.put(`/rule/${id}/status`, { status })
}

/** 规则执行日志（rule_execute_log） */
export function pageRuleLogs(params) {
  return request.get('/rule/log/page', { params })
}
