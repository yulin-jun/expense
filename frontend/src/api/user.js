import request, { postForm } from './request'

/**
 * 用户与认证接口（后端 UserController：/user/**）
 *
 * 系统不开放自助注册，账号由「权限管理 → 人员管理」的管理员创建与调整。
 */

/**
 * 登录
 * @param {{ username: string, password: string }} data
 * @returns {Promise<string>} JWT 令牌（Result.data 为字符串）
 */
export function login(data) {
  return postForm('/user/login', {
    username: data.username,
    password: data.password
  })
}

/**
 * 当前登录人资料、角色与权限标识（菜单/按钮权限依据）
 * @returns {Promise<{ id:number, username:string, realName:string, roles:Array, permissions:string[], isAdmin:boolean }>}
 */
export function getMe() {
  return request.get('/user/me')
}

/** 人员下拉（部门负责人选择，登录即可访问，按数据权限过滤） */
export function listUserOptions() {
  return request.get('/user/options')
}

/**
 * 人员分页
 * @param {object} params
 * @param {number} [params.pageNum=1]
 * @param {number} [params.pageSize=10]
 * @param {string} [params.keyword] 账号 / 姓名 / 手机号 / 工号
 * @param {number} [params.status] 0 正常 1 禁用
 * @param {number} [params.roleId] 按角色筛选
 */
export function pageUsers(params) {
  return request.get('/user/page', { params })
}

/**
 * 新建人员
 * @param {object} data
 * @param {string} data.username 账号
 * @param {string} data.password 初始密码
 * @param {string} data.realName 姓名
 * @param {number[]} data.roleIds 角色 ID
 */
export function createUser(data) {
  return request.post('/user', data)
}

/**
 * 修改基础资料（不含账号、密码、状态、角色）
 * @param {number} id
 * @param {object} data
 */
export function updateUser(id, data) {
  return request.put(`/user/${id}`, data)
}

/**
 * 启用 / 禁用
 * @param {number} id
 * @param {number} status 0 正常 1 禁用
 */
export function updateUserStatus(id, status) {
  return request.put(`/user/${id}/status`, { status })
}

/**
 * 重置密码
 * @param {number} id
 * @param {string} password 新密码，6 ~ 32 位
 */
export function resetUserPassword(id, password) {
  return request.put(`/user/${id}/password`, { password })
}

/**
 * 逻辑删除人员
 * @param {number} id
 */
export function deleteUser(id) {
  return request.delete(`/user/${id}`)
}

/**
 * 分配角色（全量覆盖）
 * @param {number} id
 * @param {number[]} roleIds
 */
export function assignUserRoles(id, roleIds) {
  return request.put(`/user/${id}/roles`, { roleIds })
}
