import request from './request'

/**
 * 基础数据接口：项目 / 费用标准 / 规则引擎
 * 对应 project、expense_standard、rule + rule_condition 表。
 * 状态：后端尚未提供对应 Controller，以下为约定契约。
 */

/* ------------------------------ 项目 ------------------------------ */

/** 项目分页 */
export function pageProjects(params) {
  return request.get('/project/page', { params })
}

/** 项目下拉选项（报销单选择归属项目时使用） */
export function listProjectOptions() {
  return request.get('/project/options')
}

/** 新建项目 */
export function createProject(data) {
  return request.post('/project', data)
}

/* ---------------------------- 费用标准 ---------------------------- */

/** 费用标准分页 */
export function pageStandards(params) {
  return request.get('/standard/page', { params })
}

/**
 * 按四元组匹配标准（报销类型 + 费用类型 + 职级 + 城市级别）
 * 用于报销单填单时实时提示限额
 * @param {{ claimType: number, expenseType: number, cityLevel: number }} params
 */
export function matchStandard(params) {
  return request.get('/standard/match', { params })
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

/** 启用/停用规则 */
export function toggleRule(id, status) {
  return request.put(`/rule/${id}/status`, { status })
}

/** 规则执行日志（rule_execute_log） */
export function pageRuleLogs(params) {
  return request.get('/rule/log/page', { params })
}
