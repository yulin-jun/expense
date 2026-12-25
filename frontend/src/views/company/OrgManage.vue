<template>
  <div class="org-manage">
    <header class="page-head">
      <div>
        <h1>机构部门</h1>
        <p>以「公司 → 部门」树形层级维护组织机构，左侧选择机构，右侧查看与编辑机构信息</p>
      </div>
      <el-button v-if="canEdit" type="primary" :icon="Plus" @click="startCreateCompany">
        新建公司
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
      <span class="text-small text-muted">（可在「权限管理 → 角色管理」调整角色的数据范围）</span>
    </div>

    <div class="org-layout">
      <aside class="panel org-aside">
        <OrgTree
          ref="orgTreeRef"
          :nodes="orgTree"
          title="机构树"
          :show-all="false"
          @select="handleTreeSelect"
        />
        <div class="tree-tip">
          展示当前账号有权限公司的完整机构层级；点击公司/部门节点查看详情{{ canEdit ? '，右侧可编辑、新增下级或删除' : '' }}
        </div>
      </aside>

      <section v-loading="loadingDetail" class="panel org-main">
        <el-empty
          v-if="mode === 'empty'"
          description="暂无可见机构，可点击右上角「新建公司」"
          :image-size="90"
        />

        <template v-else>
          <div class="org-main-head">
            <div class="org-title">
              <el-icon>
                <OfficeBuilding v-if="formType === 'company'" />
                <Folder v-else />
              </el-icon>
              <span class="org-title-text">{{ formTitle }}</span>
              <el-tag size="small" :type="formType === 'company' ? 'primary' : 'info'" effect="plain">
                {{ formType === 'company' ? '公司' : '部门' }}
              </el-tag>
              <el-tag
                v-if="mode === 'edit' && currentNode?.status === 1"
                size="small"
                type="warning"
                effect="plain"
              >
                停用
              </el-tag>
            </div>

            <div v-if="canEdit" class="org-actions">
              <template v-if="mode === 'edit'">
                <el-button
                  v-if="formType === 'company'"
                  :icon="Plus"
                  @click="startCreateDeptForCompany"
                >
                  新增部门
                </el-button>
                <el-button v-else :icon="Plus" @click="startCreateSubDept">新增下级部门</el-button>
                <el-button type="danger" plain :icon="Delete" @click="handleDelete">删除</el-button>
              </template>
              <el-button v-else @click="cancelCreate">取消</el-button>
            </div>
          </div>

          <el-alert
            v-if="!canEdit"
            type="info"
            :closable="false"
            show-icon
            class="readonly-tip"
            title="当前账号仅可查看机构信息；如需维护请联系管理员分配 company:edit 权限"
          />

          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-width="100px"
            :disabled="!canEdit"
            class="org-form"
          >
            <el-row :gutter="18">
              <template v-if="formType === 'company'">
                <el-col :span="12">
                  <el-form-item label="公司编码" prop="companyCode">
                    <el-input
                      v-model.trim="form.companyCode"
                      placeholder="如 C003"
                      maxlength="32"
                    />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="公司名称" prop="companyName">
                    <el-input v-model.trim="form.companyName" placeholder="请输入公司名称" maxlength="128" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="联系人" prop="contactPerson">
                    <el-input v-model.trim="form.contactPerson" placeholder="选填" maxlength="32" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="联系电话" prop="phone">
                    <el-input v-model.trim="form.phone" placeholder="选填" maxlength="32" />
                  </el-form-item>
                </el-col>
                <el-col :span="24">
                  <el-form-item label="公司地址" prop="address">
                    <el-input
                      v-model.trim="form.address"
                      type="textarea"
                      :rows="2"
                      placeholder="选填"
                      maxlength="255"
                      show-word-limit
                    />
                  </el-form-item>
                </el-col>
              </template>

              <template v-else>
                <el-col :span="12">
                  <el-form-item label="部门编码" prop="deptCode">
                    <el-input
                      v-model.trim="form.deptCode"
                      placeholder="如 D007"
                      maxlength="32"
                    />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="部门名称" prop="deptName">
                    <el-input v-model.trim="form.deptName" placeholder="请输入部门名称" maxlength="64" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="所属公司" prop="companyId">
                    <el-select
                      v-model="form.companyId"
                      placeholder="请选择所属公司"
                      style="width: 100%"
                      @change="handleDeptCompanyChange"
                    >
                      <el-option
                        v-for="item in companyChoices"
                        :key="item.id"
                        :label="item.label"
                        :value="item.id"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="上级部门" prop="parentId">
                    <el-select
                      v-model="form.parentId"
                      placeholder="无（作为公司顶级部门）"
                      style="width: 100%"
                      :disabled="!form.companyId"
                    >
                      <el-option label="无（作为公司顶级部门）" :value="0" />
                      <el-option
                        v-for="item in parentChoices"
                        :key="item.id"
                        :label="item.label"
                        :value="item.id"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="部门负责人" prop="leaderId">
                    <el-select
                      v-model="form.leaderId"
                      placeholder="未指定（可选）"
                      clearable
                      filterable
                      style="width: 100%"
                      :disabled="!form.companyId"
                    >
                      <el-option
                        v-for="item in leaderChoices"
                        :key="item.id"
                        :label="item.label"
                        :value="item.id"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="联系电话" prop="phone">
                    <el-input v-model.trim="form.phone" placeholder="选填" maxlength="32" />
                  </el-form-item>
                </el-col>
              </template>

              <el-col :span="12">
                <el-form-item label="状态" prop="status">
                  <el-select v-model="form.status" style="width: 100%">
                    <el-option label="启用" :value="0" />
                    <el-option label="停用" :value="1" />
                  </el-select>
                </el-form-item>
              </el-col>

              <el-col v-if="mode === 'edit'" :span="12">
                <el-form-item label="创建时间">
                  <span class="readonly-value">{{ formatDate(form.createTime, true) }}</span>
                </el-form-item>
              </el-col>
            </el-row>

            <div v-if="canEdit" class="form-actions">
              <el-button v-if="mode === 'create'" @click="cancelCreate">取消</el-button>
              <el-button type="primary" :loading="saving" @click="submitForm">
                {{ mode === 'create' ? '创建' : '保存' }}
              </el-button>
            </div>
          </el-form>
        </template>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Folder, Lock, OfficeBuilding, Plus } from '@element-plus/icons-vue'

import OrgTree from '@/components/OrgTree.vue'
import {
  createCompany,
  createDept,
  deleteCompany,
  deleteDept,
  getCompany,
  getDept,
  getOrgTree,
  updateCompany,
  updateDept
} from '@/api/system'
import { listUserOptions } from '@/api/user'
import { showError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { formatDate } from '@/utils/format'

const userStore = useUserStore()

const canEdit = computed(() => userStore.hasPermission('company:edit'))
const profile = computed(() => userStore.profile || {})

const orgTree = ref([])
const userOptions = ref([])
const orgTreeRef = ref(null)
const formRef = ref(null)

/** empty：未选中；edit：编辑选中节点；create：新建公司 / 部门 */
const mode = ref('empty')
const formType = ref('company')
const currentNode = ref(null)
const lastSelected = ref(null)
const loadingDetail = ref(false)
const saving = ref(false)

const emptyForm = () => ({
  id: null,
  createTime: '',
  companyCode: '',
  companyName: '',
  contactPerson: '',
  address: '',
  deptCode: '',
  deptName: '',
  companyId: null,
  parentId: 0,
  leaderId: null,
  leaderName: '',
  parentName: '',
  phone: '',
  status: 0
})

const form = reactive(emptyForm())

const formTitle = computed(() => {
  if (formType.value === 'company') {
    if (mode.value === 'create') return '新建公司'
    return form.companyName || currentNode.value?.name || '公司详情'
  }
  if (mode.value === 'create') {
    return form.parentId > 0 ? '新建下级部门' : '新建部门'
  }
  return form.deptName || currentNode.value?.name || '部门详情'
})

const rules = computed(() => {
  const phoneRule = [{ max: 32, message: '联系电话不能超过 32 个字符', trigger: 'blur' }]
  if (formType.value === 'company') {
    return {
      companyCode: [
        { required: true, message: '请输入公司编码', trigger: 'blur' },
        {
          pattern: /^[A-Za-z0-9_-]{2,32}$/,
          message: '公司编码为 2 ~ 32 位字母、数字、下划线或短横线',
          trigger: 'blur'
        }
      ],
      companyName: [
        { required: true, message: '请输入公司名称', trigger: 'blur' },
        { max: 128, message: '公司名称不能超过 128 个字符', trigger: 'blur' }
      ],
      contactPerson: [{ max: 32, message: '联系人不能超过 32 个字符', trigger: 'blur' }],
      phone: phoneRule,
      address: [{ max: 255, message: '公司地址不能超过 255 个字符', trigger: 'blur' }],
      status: [{ required: true, message: '请选择状态', trigger: 'change' }]
    }
  }
  return {
    deptCode: [
      { required: true, message: '请输入部门编码', trigger: 'blur' },
      {
        pattern: /^[A-Za-z0-9_-]{2,32}$/,
        message: '部门编码为 2 ~ 32 位字母、数字、下划线或短横线',
        trigger: 'blur'
      }
    ],
    deptName: [
      { required: true, message: '请输入部门名称', trigger: 'blur' },
      { max: 64, message: '部门名称不能超过 64 个字符', trigger: 'blur' }
    ],
    companyId: [{ required: true, message: '请选择所属公司', trigger: 'change' }],
    phone: phoneRule,
    status: [{ required: true, message: '请选择状态', trigger: 'change' }]
  }
})

/* ----------------------------- 选项计算 ----------------------------- */

/** 所属公司选项（来自当前可见机构树，包含停用公司） */
const companyChoices = computed(() =>
  orgTree.value.map((node) => ({
    id: node.id,
    label: node.status === 1 ? `${node.name}（停用）` : node.name
  }))
)

/** 展平机构树中的部门，附带层级用于下拉缩进 */
const flatDepts = computed(() => {
  const list = []
  const walk = (nodes, depth = 0) => {
    ;(nodes || []).forEach((node) => {
      if (node.type === 'dept') {
        list.push({
          id: node.id,
          name: node.name,
          companyId: node.companyId,
          status: node.status,
          depth
        })
      }
      walk(node.children, node.type === 'dept' ? depth + 1 : depth)
    })
  }
  walk(orgTree.value)
  return list
})

/** 当前编辑部门及其全部下级ID（选择上级部门时排除，避免形成环） */
const selfSubtreeIds = computed(() => {
  const result = new Set()
  if (formType.value !== 'dept' || mode.value !== 'edit' || !form.id) return result
  const key = `dept-${form.id}`
  const target = findNodeByKey(orgTree.value, key)
  if (!target) return result
  const collect = (node) => {
    if (node.type === 'dept') result.add(node.id)
    ;(node.children || []).forEach(collect)
  }
  collect(target)
  return result
})

/** 上级部门选项：限同公司，且不含当前部门自身及下级；
 *  若当前上级部门不在可见树内（如仅可见本部门及以下），用详情返回的 parentName 兜底显示 */
const parentChoices = computed(() => {
  const list = flatDepts.value
    .filter(
      (item) =>
        item.companyId === form.companyId &&
        item.id !== form.id &&
        !selfSubtreeIds.value.has(item.id)
    )
    .map((item) => ({
      id: item.id,
      label:
        `${'　'.repeat(item.depth)}${item.name}${item.status === 1 ? '（停用）' : ''}`
    }))
  if (form.parentId > 0 && !list.some((item) => item.id === form.parentId)) {
    list.unshift({
      id: form.parentId,
      label: form.parentName || `上级部门#${form.parentId}`
    })
  }
  return list
})

/** 详情中记录的原始上级部门（可能不在当前数据范围的可见树内） */
const originalParent = ref({ id: 0, companyId: null })

/** 部门负责人选项：仅当前所属公司人员 */
const leaderChoices = computed(() => {
  const list = userOptions.value
    .filter((item) => item.companyId === form.companyId)
    .map((item) => ({
      id: item.id,
      label: `${item.realName || item.username}${item.deptName ? `（${item.deptName}）` : ''}`
    }))
  if (form.leaderId && !list.some((item) => item.id === form.leaderId)) {
    list.unshift({ id: form.leaderId, label: form.leaderName || `用户#${form.leaderId}` })
  }
  return list
})

/* ----------------------------- 数据加载 ----------------------------- */

function findNodeByKey(nodes, key) {
  if (!key) return null
  for (const node of nodes || []) {
    if (node.key === key) return node
    const found = findNodeByKey(node.children, key)
    if (found) return found
  }
  return null
}

function findFirstNode(nodes) {
  const roots = Array.isArray(nodes) ? nodes : []
  return roots.find((item) => item.type === 'company') || roots[0] || null
}

function resetForm() {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

async function loadTree() {
  try {
    const tree = await getOrgTree(true, 'company')
    orgTree.value = Array.isArray(tree) ? tree : []
  } catch (error) {
    orgTree.value = []
    showError(error, '机构树加载失败')
  }
}

async function loadUserOptions() {
  try {
    const list = await listUserOptions()
    userOptions.value = Array.isArray(list) ? list : []
  } catch (error) {
    userOptions.value = []
    showError(error, '人员选项加载失败')
  }
}

async function selectNode(node) {
  if (!node) return
  mode.value = 'edit'
  formType.value = node.type
  currentNode.value = node
  lastSelected.value = node
  loadingDetail.value = true
  try {
    resetForm()
    if (node.type === 'company') {
      const detail = await getCompany(node.id)
      Object.assign(form, {
        id: detail.id,
        createTime: detail.createTime || '',
        companyCode: detail.companyCode || '',
        companyName: detail.companyName || '',
        contactPerson: detail.contactPerson || '',
        phone: detail.phone || '',
        address: detail.address || '',
        status: detail.status ?? 0
      })
    } else {
      const detail = await getDept(node.id)
      Object.assign(form, {
        id: detail.id,
        createTime: detail.createTime || '',
        deptCode: detail.deptCode || '',
        deptName: detail.deptName || '',
        companyId: detail.companyId ?? null,
        parentId: detail.parentId ?? 0,
        parentName: detail.parentName || '',
        leaderId: detail.leaderId || null,
        leaderName: detail.leaderName || '',
        phone: detail.phone || '',
        status: detail.status ?? 0
      })
      originalParent.value = {
        id: detail.parentId ?? 0,
        companyId: detail.companyId ?? null
      }
    }
    await nextTick()
    formRef.value?.clearValidate()
    orgTreeRef.value?.setCurrent(node.key)
  } catch (error) {
    mode.value = 'empty'
    currentNode.value = null
    showError(error, '机构详情加载失败')
  } finally {
    loadingDetail.value = false
  }
}

function handleTreeSelect(node) {
  if (!node) return
  selectNode(node)
}

/* ----------------------------- 新建 / 取消 ----------------------------- */

function startCreateCompany() {
  mode.value = 'create'
  formType.value = 'company'
  currentNode.value = null
  resetForm()
  orgTreeRef.value?.clearCurrent()
  nextTick(() => formRef.value?.clearValidate())
}

function startCreateDept(companyId, parentId) {
  mode.value = 'create'
  formType.value = 'dept'
  currentNode.value = null
  resetForm()
  form.companyId = companyId ?? null
  form.parentId = parentId ?? 0
  orgTreeRef.value?.clearCurrent()
  nextTick(() => formRef.value?.clearValidate())
}

function startCreateDeptForCompany() {
  startCreateDept(form.id, 0)
}

function startCreateSubDept() {
  startCreateDept(form.companyId, form.id)
}

async function cancelCreate() {
  resetForm()
  const target =
    findNodeByKey(orgTree.value, lastSelected.value?.key) || lastSelected.value || null
  if (target) {
    await selectNode(target)
    return
  }
  const first = findFirstNode(orgTree.value)
  if (first) {
    await selectNode(first)
  } else {
    mode.value = 'empty'
    currentNode.value = null
    orgTreeRef.value?.clearCurrent()
  }
}

function handleDeptCompanyChange() {
  if (form.parentId) {
    const parent = flatDepts.value.find((item) => item.id === form.parentId)
    const stillOriginal =
      form.parentId === originalParent.value.id &&
      originalParent.value.companyId === form.companyId
    if (parent) {
      if (parent.companyId !== form.companyId) {
        form.parentId = 0
        form.parentName = ''
      }
    } else if (!stillOriginal) {
      form.parentId = 0
      form.parentName = ''
    }
  }
  if (
    form.leaderId &&
    !userOptions.value.some(
      (item) => item.id === form.leaderId && item.companyId === form.companyId
    )
  ) {
    form.leaderId = null
    form.leaderName = ''
  }
}

/* ----------------------------- 保存 / 删除 ----------------------------- */

async function reloadAndSelect(type, id) {
  await loadTree()
  const node = findNodeByKey(orgTree.value, `${type}-${id}`)
  if (node) {
    await selectNode(node)
    return
  }
  const first = findFirstNode(orgTree.value)
  if (first) {
    await selectNode(first)
  } else {
    mode.value = 'empty'
    currentNode.value = null
    resetForm()
    orgTreeRef.value?.clearCurrent()
  }
}

async function submitForm() {
  if (saving.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const isCreate = mode.value === 'create'
  saving.value = true
  try {
    if (formType.value === 'company') {
      const payload = {
        companyCode: form.companyCode.trim(),
        companyName: form.companyName.trim(),
        contactPerson: (form.contactPerson || '').trim(),
        phone: (form.phone || '').trim(),
        address: (form.address || '').trim(),
        status: form.status
      }
      if (isCreate) {
        const created = await createCompany(payload)
        ElMessage.success('公司创建成功')
        await reloadAndSelect('company', created?.id)
      } else {
        await updateCompany(form.id, payload)
        ElMessage.success('公司信息已更新')
        await reloadAndSelect('company', form.id)
      }
    } else {
      const payload = {
        deptCode: form.deptCode.trim(),
        deptName: form.deptName.trim(),
        companyId: form.companyId,
        parentId: form.parentId ?? 0,
        leaderId: form.leaderId || 0,
        phone: (form.phone || '').trim(),
        status: form.status
      }
      if (isCreate) {
        const created = await createDept(payload)
        ElMessage.success('部门创建成功')
        await reloadAndSelect('dept', created?.id)
      } else {
        await updateDept(form.id, payload)
        ElMessage.success('部门信息已更新')
        await reloadAndSelect('dept', form.id)
      }
    }
  } catch (error) {
    showError(error, isCreate ? '创建失败' : '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleDelete() {
  const isCompany = formType.value === 'company'
  const name = isCompany ? form.companyName : form.deptName
  const message = isCompany
    ? `确认删除公司「${name}」？公司下仍有部门或报销单时将无法删除。`
    : `确认删除部门「${name}」？部门下仍有下级部门或人员时将无法删除。`

  try {
    await ElMessageBox.confirm(message, isCompany ? '删除公司' : '删除部门', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  const targetId = form.id
  const nextKey = isCompany
    ? null
    : form.parentId > 0
      ? `dept-${form.parentId}`
      : `company-${form.companyId}`

  saving.value = true
  try {
    if (isCompany) {
      await deleteCompany(targetId)
    } else {
      await deleteDept(targetId)
    }
    ElMessage.success('已删除')
    await loadTree()

    let node = nextKey ? findNodeByKey(orgTree.value, nextKey) : null
    if (!node) node = findFirstNode(orgTree.value)
    lastSelected.value = node || null
    if (node) {
      await selectNode(node)
    } else {
      mode.value = 'empty'
      currentNode.value = null
      resetForm()
      orgTreeRef.value?.clearCurrent()
    }
  } catch (error) {
    showError(error, '删除失败')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadTree(), loadUserOptions()])
  const first = findFirstNode(orgTree.value)
  if (first) {
    await selectNode(first)
  } else {
    mode.value = 'empty'
  }
})
</script>

<style scoped>
.org-manage {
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
  flex: 0 0 260px;
  width: 260px;
  overflow: hidden;
  padding-bottom: 8px;
}

.tree-tip {
  margin: 0 12px;
  padding: 8px 10px;
  border-top: 1px dashed var(--app-border);
  font-size: 12px;
  color: var(--app-text-muted);
  line-height: 1.6;
}

.org-main {
  flex: 1;
  min-width: 0;
  min-height: 420px;
}

.org-main.panel {
  margin-top: 0;
  padding: 0;
}

.org-main-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--app-border);
}

.org-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.org-title .el-icon {
  font-size: 18px;
  color: var(--app-primary);
}

.org-title-text {
  font-size: 16px;
  font-weight: 600;
  color: var(--app-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.org-actions {
  display: flex;
  flex: 0 0 auto;
  gap: 8px;
}

.readonly-tip {
  margin: 16px 20px 0;
  width: auto;
}

.org-form {
  padding: 20px 24px 8px;
}

.org-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.readonly-value {
  font-size: 13px;
  color: var(--app-text-secondary);
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 0 8px;
  border-top: 1px dashed var(--app-border);
}
</style>
