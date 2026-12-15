import request from './request'

/**
 * 权限模块接口：角色、权限项、部门下拉
 * 后端对应 RoleController（/api/role）、PermissionController（/api/permission）、DeptController（/api/dept）
 */

/** 全部角色（含停用状态） */
export function listRoles() {
  return request.get('/role/list')
}

/** 新建角色，返回 { id } */
export function createRole(data) {
  return request.post('/role', data)
}

/** 修改角色基础信息 */
export function updateRole(id, data) {
  return request.put(`/role/${id}`, data)
}

/** 删除角色（已分配人员或内置管理员角色会被后端拒绝） */
export function deleteRole(id) {
  return request.delete(`/role/${id}`)
}

/** 角色当前已勾选的权限 ID 数组 */
export function getRolePermissions(id) {
  return request.get(`/role/${id}/permissions`)
}

/**
 * 修改角色权限（全量覆盖）
 * @param {number} id 角色 ID
 * @param {number[]} permIds 权限 ID 数组，可传空数组表示清空
 */
export function updateRolePermissions(id, permIds) {
  return request.put(`/role/${id}/permissions`, { permIds })
}

/** 全部启用权限（角色权限配置页的勾选数据源） */
export function listPermissions() {
  return request.get('/permission/list')
}

/** 部门下拉选项 */
export function listDeptOptions() {
  return request.get('/dept/options')
}
