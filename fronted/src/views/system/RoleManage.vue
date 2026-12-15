<template>
  <div class="role-manage">
    <header class="page-head">
      <div>
        <h1>角色管理</h1>
        <p>维护角色基础信息与启用状态；角色对应的功能权限请在「角色权限」页配置</p>
      </div>
      <el-button v-if="canEdit" type="primary" :icon="Plus" @click="openCreate">
        新建角色
      </el-button>
    </header>

    <section class="panel">
      <div class="toolbar">
        <el-input
          v-model.trim="query.keyword"
          placeholder="角色编码 / 名称"
          clearable
          style="width: 230px"
        />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="启用" :value="0" />
          <el-option label="停用" :value="1" />
        </el-select>
        <div class="toolbar-actions">
          <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="displayRoles"
        row-key="id"
        stripe
        border
        :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
        empty-text="暂无角色"
      >
        <el-table-column prop="sortNo" label="排序" width="80" align="center" />

        <el-table-column prop="roleCode" label="角色编码" width="170">
          <template #default="{ row }">
            <span class="mono">{{ row.roleCode }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="roleName" label="角色名称" width="160" />

        <el-table-column label="数据范围" width="140">
          <template #default="{ row }">
            {{ dictStore.label('DataScope', row.dataScope) }}
          </template>
        </el-table-column>

        <el-table-column prop="description" label="说明" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>

        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 0"
              :disabled="!canEdit || isAdminRole(row)"
              inline-prompt
              active-text="启用"
              inactive-text="停用"
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>

        <el-table-column v-if="canEdit" label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button
              link
              type="danger"
              size="small"
              :disabled="isAdminRole(row)"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <!-- 新建 / 编辑角色 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑角色' : '新建角色'"
      width="540px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input
            v-model.trim="form.roleCode"
            :disabled="isAdminEditing"
            placeholder="如 AUDITOR，字母开头，2~32 位字母/数字/下划线"
          />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model.trim="form.roleName" placeholder="如 审计专员" />
        </el-form-item>
        <el-form-item label="数据范围" prop="dataScope">
          <el-select v-model="form.dataScope" :disabled="isAdminEditing" style="width: 100%">
            <el-option
              v-for="item in dictStore.options('DataScope')"
              :key="item.code"
              :label="item.label"
              :value="item.code"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="显示排序" prop="sortNo">
          <el-input-number v-model="form.sortNo" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status" :disabled="isAdminEditing">
            <el-radio :value="0">启用</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="角色说明" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="选填"
          />
        </el-form-item>
        <p v-if="isAdminEditing" class="text-small text-muted admin-tip">
          内置管理员角色的编码、数据范围与状态不可修改，仅可调整名称、排序与说明。
        </p>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ isEdit ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshLeft } from '@element-plus/icons-vue'

import { createRole, deleteRole, listRoles, updateRole } from '@/api/system'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'

const dictStore = useDictStore()
const userStore = useUserStore()

/** 新建 / 编辑 / 删除 / 启停用均要求 user:edit */
const canEdit = computed(() => userStore.hasPermission('user:edit'))

const isAdminRole = (role) => String(role?.roleCode || '').toUpperCase() === 'ADMIN'

const loading = ref(false)
const saving = ref(false)
const roles = ref([])

const query = reactive({
  keyword: '',
  status: null
})

/** 角色数量少，直接本地过滤；按 sortNo 升序展示 */
const displayRoles = computed(() => {
  const keyword = query.keyword.toLowerCase()
  return roles.value
    .filter((role) => {
      if (query.status !== null && query.status !== '' && role.status !== query.status) return false
      if (!keyword) return true
      return (
        String(role.roleCode || '').toLowerCase().includes(keyword) ||
        String(role.roleName || '').toLowerCase().includes(keyword)
      )
    })
    .slice()
    .sort((a, b) => (a.sortNo ?? 0) - (b.sortNo ?? 0) || a.id - b.id)
})

async function loadRoles() {
  loading.value = true
  try {
    const list = await listRoles()
    roles.value = Array.isArray(list) ? list : []
  } catch (error) {
    roles.value = []
    showError(error, '角色列表加载失败')
  } finally {
    loading.value = false
  }
}

function handleReset() {
  query.keyword = ''
  query.status = null
}

/* ----------------------------- 新建 / 编辑 ----------------------------- */

const dialogVisible = ref(false)
const isEdit = ref(false)
const editingRole = ref(null)
const formRef = ref(null)

const emptyForm = () => ({
  roleCode: '',
  roleName: '',
  dataScope: 3,
  sortNo: 0,
  status: 0,
  description: ''
})

const form = reactive(emptyForm())

const isAdminEditing = computed(() => isEdit.value && isAdminRole(editingRole.value))

const rules = {
  roleCode: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    {
      pattern: /^[A-Za-z][A-Za-z0-9_]{1,31}$/,
      message: '角色编码为 2 ~ 32 位字母、数字或下划线，且以字母开头',
      trigger: 'blur'
    }
  ],
  roleName: [
    { required: true, message: '请输入角色名称', trigger: 'blur' },
    { max: 32, message: '角色名称不能超过 32 个字符', trigger: 'blur' }
  ],
  dataScope: [{ required: true, message: '请选择数据范围', trigger: 'change' }]
}

function resetForm() {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function openCreate() {
  isEdit.value = false
  editingRole.value = null
  resetForm()
  dialogVisible.value = true
}

function openEdit(role) {
  isEdit.value = true
  editingRole.value = role
  resetForm()
  Object.assign(form, {
    roleCode: role.roleCode || '',
    roleName: role.roleName || '',
    dataScope: role.dataScope ?? 3,
    sortNo: role.sortNo ?? 0,
    status: role.status ?? 0,
    description: role.description || ''
  })
  dialogVisible.value = true
}

/** 后端 PUT /api/role/{id} 为全量更新，因此状态切换也传完整字段 */
function buildPayload(role) {
  return {
    roleCode: role.roleCode,
    roleName: role.roleName,
    dataScope: role.dataScope ?? 3,
    sortNo: role.sortNo ?? 0,
    status: role.status,
    description: role.description || ''
  }
}

async function submitForm() {
  if (saving.value || !formRef.value) return

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {
    roleCode: form.roleCode.trim(),
    roleName: form.roleName.trim(),
    dataScope: form.dataScope,
    sortNo: form.sortNo ?? 0,
    status: form.status,
    description: (form.description || '').trim()
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateRole(editingRole.value.id, payload)
      ElMessage.success('角色已更新')
    } else {
      await createRole(payload)
      ElMessage.success('角色创建成功，可在「角色权限」中配置权限')
    }
    dialogVisible.value = false
    await loadRoles()
  } catch (error) {
    showError(error, isEdit.value ? '保存失败' : '创建失败')
  } finally {
    saving.value = false
  }
}

async function handleStatusChange(role, enabled) {
  const status = enabled ? 0 : 1
  if (status === 1) {
    try {
      await ElMessageBox.confirm(
        `停用后「${role.roleName}」将不再授予人员对应权限，确认停用？`,
        '停用角色',
        { type: 'warning', confirmButtonText: '停用', cancelButtonText: '取消' }
      )
    } catch {
      // 取消后刷新列表，让受控开关回到原状态
      await loadRoles()
      return
    }
  }

  try {
    await updateRole(role.id, { ...buildPayload(role), status })
    ElMessage.success(status === 0 ? '已启用' : '已停用')
  } catch (error) {
    showError(error, '状态更新失败')
  } finally {
    // 无论成功失败都以服务端为准（失败时开关回弹）
    await loadRoles()
  }
}

async function handleDelete(role) {
  try {
    await ElMessageBox.confirm(
      `删除后「${role.roleName}（${role.roleCode}）」及其权限配置不可恢复；角色编码在库中仍被占用。确定删除？`,
      '删除角色',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  try {
    await deleteRole(role.id)
    ElMessage.success('角色已删除')
    await loadRoles()
  } catch (error) {
    showError(error, '删除失败')
  }
}

onMounted(loadRoles)
</script>

<style scoped>
.role-manage {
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

.mono {
  font-family: 'JetBrains Mono', Consolas, monospace;
  font-size: 12px;
}

.admin-tip {
  margin: 0;
  line-height: 1.6;
}

.role-manage :deep(.el-table) {
  border-left: none;
  border-right: none;
}

.role-manage :deep(.el-table__cell) {
  font-size: 13px;
}
</style>
