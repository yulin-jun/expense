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

/** 部门下拉选项，可按公司过滤 */
export function listDeptOptions(companyId) {
  return request.get('/dept/options', {
    params: companyId ? { companyId } : undefined
  })
}

/** 公司下拉选项（按当前用户数据权限过滤） */
export function listCompanyOptions() {
  return request.get('/company/options')
}

/** 公司分页（按当前用户数据权限过滤） */
export function pageCompanies(params) {
  return request.get('/company/page', { params })
}

/** 公司详情 */
export function getCompany(id) {
  return request.get(`/company/${id}`)
}

/** 新建公司，返回 { id } */
export function createCompany(data) {
  return request.post('/company', data)
}

/** 修改公司 */
export function updateCompany(id, data) {
  return request.put(`/company/${id}`, data)
}

/** 删除公司（逻辑删除，仍有部门或报销单时会被拒绝） */
export function deleteCompany(id) {
  return request.delete(`/company/${id}`)
}

/**
 * 组织树（公司 → 部门），按当前用户数据权限过滤
 * @param {boolean} includeDisabled 是否包含停用机构（机构部门页传 true）
 * @param {'dept'|'company'} scope dept：部门范围仅展示授权部门及下级；
 *   company：机构部门页按公司整体展示，对某公司有权限即可看到该公司完整层级
 */
export function getOrgTree(includeDisabled = false, scope = '') {
  const params = {}
  if (includeDisabled) params.includeDisabled = true
  if (scope) params.scope = scope
  return request.get('/dept/tree', {
    params: Object.keys(params).length ? params : undefined
  })
}

/** 部门详情 */
export function getDept(id) {
  return request.get(`/dept/${id}`)
}

/** 新建部门，返回 { id } */
export function createDept(data) {
  return request.post('/dept', data)
}

/** 修改部门 */
export function updateDept(id, data) {
  return request.put(`/dept/${id}`, data)
}

/** 删除部门（逻辑删除，存在下级部门或人员时会被拒绝） */
export function deleteDept(id) {
  return request.delete(`/dept/${id}`)
}
