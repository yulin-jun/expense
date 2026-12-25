<template>
  <div class="user-manage">
    <header class="page-head">
      <div>
        <h1>人员管理</h1>
        <p>
          共 {{ total }} 名人员，可维护人员资料、启用状态与角色权限
          <span class="text-muted">（不开放自助注册，账号由管理员在此创建）</span>
        </p>
      </div>
      <el-button v-if="canEdit" type="primary" :icon="Plus" @click="openCreate">
        新建人员
      </el-button>
    </header>

    <div class="scope-bar">
      <el-icon><Lock /></el-icon>
      <span>
        当前账号：<strong>{{ profile.companyName || '-' }}</strong> /
        <strong>{{ profile.deptName || '-' }}</strong>
      </span>
      <el-divider direction="vertical" />
      <span>
        数据范围：<strong>{{ profile.dataScopeDesc || '未配置' }}</strong>
      </span>
      <span v-if="isAdmin" class="text-small text-muted">
        （管理员可访问全部公司、部门及人员数据）
      </span>
    </div>

    <div class="org-layout">
      <aside class="panel org-aside">
        <OrgTree ref="orgTreeRef" :nodes="orgTree" @select="handleOrgSelect" />
      </aside>

      <section class="panel org-main">
        <div class="toolbar">
          <el-input
            v-model.trim="query.keyword"
            placeholder="账号 / 姓名 / 手机号 / 工号"
            clearable
            style="width: 230px"
            @keyup.enter="handleSearch"
          />

          <el-select v-model="query.roleId" placeholder="角色" clearable style="width: 150px">
          <el-option
            v-for="item in roles"
            :key="item.id"
            :label="item.roleName"
            :value="item.id"
          />
        </el-select>

        <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="正常" :value="0" />
          <el-option label="禁用" :value="1" />
        </el-select>

        <div class="toolbar-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
        </div>
      </div>

      <div v-if="selectedOrg" class="current-node">
        当前节点：<strong>{{ selectedOrg.name }}</strong>
        <span class="text-muted text-small">
          （{{ selectedOrg.type === 'company' ? '公司' : '部门' }}，含下级部门）
        </span>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        stripe
        border
        :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
        empty-text="暂无人员"
      >
        <el-table-column prop="username" label="账号" width="130" fixed="left" />

        <el-table-column prop="realName" label="姓名" width="100">
          <template #default="{ row }">{{ row.realName || '-' }}</template>
        </el-table-column>

        <el-table-column prop="employeeNo" label="工号" width="100">
          <template #default="{ row }">{{ row.employeeNo || '-' }}</template>
        </el-table-column>

        <el-table-column prop="companyName" label="所属公司" width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.companyName || '未分配' }}</template>
        </el-table-column>

        <el-table-column prop="deptName" label="部门" width="130">
          <template #default="{ row }">{{ row.deptName || '未分配' }}</template>
        </el-table-column>

        <el-table-column prop="position" label="岗位" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.position || '-' }}</template>
        </el-table-column>

        <el-table-column prop="jobLevel" label="职级" width="80" align="center">
          <template #default="{ row }">{{ row.jobLevel || '-' }}</template>
        </el-table-column>

        <el-table-column label="角色" min-width="170">
          <template #default="{ row }">
            <template v-if="row.roleNames?.length">
              <el-tag
                v-for="name in row.roleNames"
                :key="name"
                size="small"
                effect="plain"
                class="role-tag"
              >
                {{ name }}
              </el-tag>
            </template>
            <span v-else class="text-muted">未分配</span>
          </template>
        </el-table-column>

        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>

        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 0"
              :disabled="!canEdit || isSelf(row)"
              inline-prompt
              active-text="正常"
              inactive-text="禁用"
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>

        <el-table-column label="最后登录" width="165" align="center">
          <template #default="{ row }">
            <span class="text-small">{{ formatDate(row.lastLoginTime, true) }}</span>
          </template>
        </el-table-column>

        <el-table-column v-if="canEdit" label="操作" width="240" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button link type="primary" size="small" @click="openRoles(row)">
              角色
            </el-button>
            <el-button link type="warning" size="small" @click="handleResetPassword(row)">
              重置密码
            </el-button>
            <el-button
              link
              type="danger"
              size="small"
              :disabled="isSelf(row)"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSearch"
          @current-change="loadUsers"
        />
      </div>
      </section>
    </div>

    <!-- 新建 / 编辑人员 -->
    <el-dialog
      v-model="formVisible"
      :title="isEdit ? '编辑人员' : '新建人员'"
      width="640px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="账号" prop="username">
              <el-input
                v-model.trim="form.username"
                :disabled="isEdit"
                placeholder="3~32 位字母、数字或下划线"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="!isEdit" :span="12">
            <el-form-item label="初始密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                show-password
                placeholder="6 ~ 32 位"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="isEdit" :span="12">
            <el-form-item label="角色">
              <span class="text-muted">请在列表「角色」中调整</span>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="姓名" prop="realName">
              <el-input v-model.trim="form.realName" placeholder="真实姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工号" prop="employeeNo">
              <el-input v-model.trim="form.employeeNo" placeholder="如 A0006" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="所属公司" prop="companyId">
              <el-select
                v-model="form.companyId"
                placeholder="请选择公司"
                style="width: 100%"
                @change="handleFormCompanyChange"
              >
                <el-option
                  v-for="item in companies"
                  :key="item.id"
                  :label="item.companyName"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门" prop="deptId">
              <el-select
                v-model="form.deptId"
                :placeholder="form.companyId ? '请选择部门' : '请先选择公司'"
                :disabled="!form.companyId"
                style="width: 100%"
              >
                <el-option
                  v-for="item in formDepts"
                  :key="item.id"
                  :label="item.deptName"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="岗位" prop="position">
              <el-input v-model.trim="form.position" placeholder="如 财务审核专员" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="职级" prop="jobLevel">
              <el-input v-model.trim="form.jobLevel" placeholder="如 P5 / M2" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="性别" prop="gender">
              <el-select v-model="form.gender" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('Gender')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model.trim="form.phone" placeholder="11 位手机号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model.trim="form.email" placeholder="name@expense.com" />
            </el-form-item>
          </el-col>

          <el-col v-if="!isEdit" :span="24">
            <el-form-item label="角色" prop="roleIds">
              <el-select
                v-model="form.roleIds"
                multiple
                placeholder="请选择角色（可多选）"
                style="width: 100%"
              >
                <el-option
                  v-for="item in roles"
                  :key="item.id"
                  :label="`${item.roleName}（${item.roleCode}）`"
                  :value="item.id"
                  :disabled="item.status === 1"
                />
              </el-select>
            </el-form-item>
          </el-col>

          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model.trim="form.remark" placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ isEdit ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 分配角色 -->
    <el-dialog v-model="roleDialogVisible" title="分配角色" width="460px">
      <p class="dialog-tip">
        人员：<strong>{{ currentRow?.realName || currentRow?.username }}</strong>
        ，勾选后保存将全量覆盖该人员原有角色。
      </p>
      <el-checkbox-group v-model="checkedRoleIds" class="role-options">
        <el-checkbox
          v-for="item in roles"
          :key="item.id"
          :value="item.id"
          :disabled="item.status === 1"
        >
          {{ item.roleName }}
          <span class="text-muted text-small">（{{ item.roleCode }}）</span>
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRoles">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Lock, Plus, RefreshLeft, Search } from '@element-plus/icons-vue'

import OrgTree from '@/components/OrgTree.vue'
import {
  assignUserRoles,
  createUser,
  deleteUser,
  pageUsers,
  resetUserPassword,
  updateUser,
  updateUserStatus
} from '@/api/user'
import { getOrgTree, listCompanyOptions, listDeptOptions, listRoles } from '@/api/system'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatDate } from '@/utils/format'

const dictStore = useDictStore()
const userStore = useUserStore()

/** 新建/编辑、分配角色、启停用等写操作统一要求 user:edit */
const canEdit = computed(() => userStore.hasPermission('user:edit'))
const profile = computed(() => userStore.profile || {})
const isAdmin = computed(() => userStore.isAdmin)

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const roles = ref([])
const companies = ref([])
const depts = ref([])
const orgTree = ref([])
const selectedOrg = ref(null)
const orgTreeRef = ref(null)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: null,
  roleId: null,
  companyId: null,
  deptId: null
})

const isSelf = (row) => row.id === userStore.userId

async function loadUsers() {
  loading.value = true
  try {
    const page = await pageUsers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      status: query.status ?? undefined,
      roleId: query.roleId ?? undefined,
      companyId: query.companyId ?? undefined,
      deptId: query.deptId ?? undefined
    })
    rows.value = page?.records ?? []
    total.value = Number(page?.total ?? 0)
  } catch (error) {
    rows.value = []
    total.value = 0
    showError(error, '人员列表加载失败')
  } finally {
    loading.value = false
  }
}

async function loadOrgTree() {
  try {
    const tree = await getOrgTree()
    orgTree.value = Array.isArray(tree) ? tree : []
  } catch (error) {
    orgTree.value = []
    showError(error, '组织树加载失败')
  }
}

async function loadOptions() {
  try {
    const [roleList, deptList, companyList] = await Promise.all([
      listRoles(),
      listDeptOptions(),
      listCompanyOptions()
    ])
    roles.value = Array.isArray(roleList) ? roleList : []
    depts.value = Array.isArray(deptList) ? deptList : []
    companies.value = Array.isArray(companyList) ? companyList : []
  } catch (error) {
    showError(error, '角色/公司/部门选项加载失败')
  }
}

function handleSearch() {
  query.pageNum = 1
  loadUsers()
}

/** 点击左侧组织树：公司节点筛公司，部门节点筛部门（含下级） */
function handleOrgSelect(node) {
  selectedOrg.value = node
  query.companyId = node?.type === 'company' ? node.id : null
  query.deptId = node?.type === 'dept' ? node.id : null
  handleSearch()
}

function handleReset() {
  query.keyword = ''
  query.status = null
  query.roleId = null
  query.companyId = null
  query.deptId = null
  selectedOrg.value = null
  orgTreeRef.value?.clearCurrent()
  handleSearch()
}

/* ----------------------------- 新建 / 编辑 ----------------------------- */

const formVisible = ref(false)
const isEdit = ref(false)
const formRef = ref(null)

const emptyForm = () => ({
  id: null,
  username: '',
  password: '',
  realName: '',
  employeeNo: '',
  companyId: null,
  deptId: null,
  position: '',
  jobLevel: '',
  phone: '',
  email: '',
  gender: 0,
  remark: '',
  roleIds: []
})

const form = reactive(emptyForm())

/** 表单部门随所选公司联动 */
const formDepts = computed(() =>
  depts.value.filter((item) => item.companyId === form.companyId)
)

function handleFormCompanyChange() {
  if (form.deptId && !formDepts.value.some((item) => item.id === form.deptId)) {
    form.deptId = null
  }
}

const rules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_]{3,32}$/,
      message: '账号为 3 ~ 32 位字母、数字或下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6 ~ 32 位', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  roleIds: [
    { type: 'array', required: true, min: 1, message: '请至少分配一个角色', trigger: 'change' }
  ]
}

function resetForm() {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function openCreate() {
  isEdit.value = false
  resetForm()
  // 若左侧选中了组织节点，默认带入人员的所属公司/部门
  const org = selectedOrg.value
  if (org?.type === 'dept') {
    form.companyId = org.companyId ?? null
    form.deptId = org.id
  } else if (org?.type === 'company') {
    form.companyId = org.id
  }
  formVisible.value = true
}

function openEdit(row) {
  isEdit.value = true
  resetForm()
  const currentDept = depts.value.find((item) => item.id === row.deptId)
  Object.assign(form, {
    id: row.id,
    username: row.username,
    realName: row.realName || '',
    employeeNo: row.employeeNo || '',
    companyId: currentDept?.companyId ?? row.companyId ?? null,
    deptId: row.deptId || null,
    position: row.position || '',
    jobLevel: row.jobLevel || '',
    phone: row.phone || '',
    email: row.email || '',
    gender: row.gender ?? 0,
    remark: row.remark || ''
  })
  formVisible.value = true
}

async function submitForm() {
  if (saving.value || !formRef.value) return

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {
    username: form.username.trim(),
    password: form.password,
    realName: form.realName.trim(),
    employeeNo: form.employeeNo.trim(),
    deptId: form.deptId || 0,
    position: form.position.trim(),
    jobLevel: form.jobLevel.trim(),
    phone: form.phone.trim(),
    email: form.email.trim(),
    gender: form.gender ?? 0,
    remark: form.remark.trim()
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateUser(form.id, payload)
      ElMessage.success('人员资料已更新')
    } else {
      await createUser({ ...payload, roleIds: form.roleIds })
      ElMessage.success('人员创建成功')
    }
    formVisible.value = false
    loadUsers()
  } catch (error) {
    showError(error, isEdit.value ? '保存失败' : '创建失败')
  } finally {
    saving.value = false
  }
}

/* ------------------------------- 角色分配 ------------------------------- */

const roleDialogVisible = ref(false)
const currentRow = ref(null)
const checkedRoleIds = ref([])

function openRoles(row) {
  currentRow.value = row
  checkedRoleIds.value = [...(row.roleIds || [])]
  roleDialogVisible.value = true
}

async function submitRoles() {
  if (saving.value) return
  if (!checkedRoleIds.value.length) {
    ElMessage.warning('请至少选择一个角色')
    return
  }

  saving.value = true
  try {
    await assignUserRoles(currentRow.value.id, checkedRoleIds.value)
    ElMessage.success('角色已更新，该人员下次请求起生效')
    roleDialogVisible.value = false
    loadUsers()
  } catch (error) {
    showError(error, '角色分配失败')
  } finally {
    saving.value = false
  }
}

/* ---------------------------- 状态 / 密码 / 删除 ---------------------------- */

async function handleStatusChange(row, enabled) {
  const status = enabled ? 0 : 1
  if (status === 1) {
    try {
      await ElMessageBox.confirm(
        `禁用后「${row.realName || row.username}」将无法登录，确认禁用？`,
        '禁用人员',
        { type: 'warning', confirmButtonText: '禁用', cancelButtonText: '取消' }
      )
    } catch {
      // 取消后强制刷新一次表格，让受控开关回到原状态
      rows.value = [...rows.value]
      return
    }
  }

  try {
    await updateUserStatus(row.id, status)
    ElMessage.success(status === 0 ? '已启用' : '已禁用')
  } catch (error) {
    showError(error, '状态更新失败')
  } finally {
    // 无论成功失败都以服务端为准（失败时开关回弹）
    loadUsers()
  }
}

async function handleResetPassword(row) {
  let password = ''
  try {
    const result = await ElMessageBox.prompt(
      `为「${row.realName || row.username}」设置新密码（6 ~ 32 位）`,
      '重置密码',
      {
        confirmButtonText: '确认重置',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '请输入新密码',
        inputValidator: (value) => {
          if (!value) return '请输入新密码'
          if (value.length < 6 || value.length > 32) return '密码长度需为 6 ~ 32 位'
          return true
        }
      }
    )
    password = result.value
  } catch {
    return
  }

  try {
    await resetUserPassword(row.id, password)
    ElMessage.success('密码已重置')
  } catch (error) {
    showError(error, '密码重置失败')
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确认删除人员「${row.realName || row.username}」？删除后该账号将无法登录，且其角色关联一并解除。`,
      '删除人员',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  try {
    await deleteUser(row.id)
    ElMessage.success('已删除')
    if (rows.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    loadUsers()
  } catch (error) {
    showError(error, '删除失败')
  }
}

onMounted(() => {
  loadOrgTree()
  loadOptions()
  loadUsers()
})
</script>

<style scoped>
.user-manage {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head h1 {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 600;
}

.page-head p {
  margin: 0;
  font-size: 13px;
  color: var(--app-text-muted);
}

.toolbar-actions {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

.role-tag {
  margin: 2px 4px 2px 0;
}

.dialog-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--app-text-secondary);
}

.role-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.scope-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  background: var(--app-primary-light);
  border: 1px solid #d6e0ff;
  border-radius: var(--app-radius);
  font-size: 13px;
  color: var(--app-text-secondary);
}

.scope-bar strong {
  color: var(--app-text);
  font-weight: 600;
}

.org-layout {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.org-aside {
  flex: 0 0 240px;
  width: 240px;
  overflow: hidden;
}

.org-main {
  flex: 1;
  min-width: 0;
}

.org-main.panel {
  margin-top: 0;
}

.current-node {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 10px 20px;
  border-bottom: 1px solid var(--app-border);
  font-size: 13px;
  color: var(--app-text-secondary);
  background: #fafbfe;
}

.current-node strong {
  color: var(--app-text);
  font-weight: 600;
}

.user-manage :deep(.el-table) {
  border-left: none;
  border-right: none;
}

.user-manage :deep(.el-table__cell) {
  font-size: 13px;
}
</style>
