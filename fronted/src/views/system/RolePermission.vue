<template>
  <div class="role-permission">
    <header class="page-head">
      <div>
        <h1>角色权限</h1>
        <p>
          按角色配置功能权限，保存后立即生效；人员通过「人员管理」分配角色获得对应权限
          <span class="text-muted">（角色增删改在「角色管理」中维护）</span>
        </p>
      </div>
    </header>

    <div class="role-layout">
      <!-- 角色列表 -->
      <section class="panel role-panel">
        <div class="panel-body">
          <span class="panel-title">角色列表</span>

          <div v-loading="rolesLoading" class="role-list">
            <div
              v-for="role in roles"
              :key="role.id"
              class="role-item"
              :class="{ active: currentRole?.id === role.id }"
              role="button"
              tabindex="0"
              @click="selectRole(role)"
              @keydown.enter="selectRole(role)"
            >
              <div class="role-item-head">
                <strong class="role-name">{{ role.roleName }}</strong>
                <el-tag
                  size="small"
                  effect="plain"
                  :type="role.status === 0 ? 'success' : 'info'"
                >
                  {{ role.status === 0 ? '启用' : '停用' }}
                </el-tag>
              </div>
              <div class="role-code">
                {{ role.roleCode }} · {{ dictStore.label('DataScope', role.dataScope) }}
              </div>
            </div>
            <el-empty
              v-if="!rolesLoading && !roles.length"
              :image-size="60"
              description="暂无角色"
            />
          </div>
        </div>
      </section>

      <!-- 权限勾选 -->
      <section class="panel perm-panel">
        <div class="panel-body">
          <div class="perm-head">
            <div>
              <span class="panel-title">
                {{ currentRole ? `${currentRole.roleName} · 权限配置` : '权限配置' }}
              </span>
              <p class="text-small text-muted perm-tip">
                勾选即授予该角色对应权限；使用该角色的所有人员共享此配置。
              </p>
            </div>
            <el-button
              v-if="canEdit"
              type="primary"
              :loading="saving"
              :disabled="!currentRole || permLoading"
              @click="savePermissions"
            >
              保存修改
            </el-button>
          </div>

          <el-alert
            v-if="!canEdit && currentRole"
            class="mb-16"
            type="info"
            :closable="false"
            show-icon
            title="当前账号没有 user:edit 权限，仅可查看角色权限"
          />

          <el-empty
            v-if="!currentRole"
            :image-size="80"
            description="请在左侧选择需要配置权限的角色"
          />

          <el-tree
            v-else
            ref="treeRef"
            v-loading="permLoading"
            :data="treeData"
            show-checkbox
            default-expand-all
            node-key="id"
            :props="treeProps"
            class="perm-tree"
            :class="{ 'is-readonly': !canEdit }"
          >
            <template #default="{ data }">
              <span class="tree-node">
                <span class="node-label">{{ data.label }}</span>
                <el-tag
                  v-if="data.permType"
                  size="small"
                  effect="plain"
                  class="node-tag"
                >
                  {{ dictStore.label('PermType', data.permType) }}
                </el-tag>
                <span v-if="data.permCode" class="node-code">{{ data.permCode }}</span>
              </span>
            </template>
          </el-tree>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'

import {
  getRolePermissions,
  listPermissions,
  listRoles,
  updateRolePermissions
} from '@/api/system'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'

const dictStore = useDictStore()
const userStore = useUserStore()

const canEdit = computed(() => userStore.hasPermission('user:edit'))

const roles = ref([])
const rolesLoading = ref(false)
const currentRole = ref(null)

const permissions = ref([])
const permLoading = ref(false)
const saving = ref(false)
const treeRef = ref(null)
const treeProps = { label: 'label', children: 'children' }

/** 权限编码前缀 → 分组名，用于把扁平权限组织成树便于勾选 */
const GROUP_LABELS = {
  claim: '报销单',
  invoice: '发票',
  rule: '规则引擎',
  flow: '流程配置',
  company: '机构部门',
  user: '用户与权限',
  report: '报表'
}

const treeData = computed(() => {
  const groups = new Map()
  permissions.value.forEach((perm) => {
    const prefix = String(perm.permCode || '').split(':')[0] || 'other'
    if (!groups.has(prefix)) {
      groups.set(prefix, {
        id: `group:${prefix}`,
        label: GROUP_LABELS[prefix] || `其他（${prefix}）`,
        children: []
      })
    }
    groups.get(prefix).children.push({
      id: perm.id,
      label: perm.permName,
      permCode: perm.permCode,
      permType: perm.permType
    })
  })
  return [...groups.values()]
})

async function loadRoles() {
  rolesLoading.value = true
  try {
    const list = await listRoles()
    roles.value = Array.isArray(list) ? list : []
    // 列表刷新后同步当前选中角色（被删除或停用则更新为最新对象）
    if (currentRole.value) {
      const fresh = roles.value.find((role) => role.id === currentRole.value.id) || null
      currentRole.value = fresh
      if (!fresh) treeRef.value?.setCheckedKeys([], false)
    }
  } catch (error) {
    roles.value = []
    showError(error, '角色列表加载失败')
  } finally {
    rolesLoading.value = false
  }
}

async function loadPermissions() {
  try {
    const list = await listPermissions()
    permissions.value = Array.isArray(list) ? list : []
  } catch (error) {
    permissions.value = []
    showError(error, '权限清单加载失败')
  }
}

async function selectRole(role) {
  currentRole.value = role
  permLoading.value = true
  try {
    const ids = await getRolePermissions(role.id)
    await nextTick()
    treeRef.value?.setCheckedKeys(Array.isArray(ids) ? ids : [], false)
  } catch (error) {
    showError(error, '角色权限加载失败')
  } finally {
    permLoading.value = false
  }
}

async function savePermissions() {
  if (saving.value || !currentRole.value || !treeRef.value) return

  const checked = treeRef.value.getCheckedKeys() || []
  const halfChecked = treeRef.value.getHalfCheckedKeys() || []
  const permIds = [
    ...new Set([...checked, ...halfChecked].filter((key) => typeof key === 'number'))
  ]

  saving.value = true
  try {
    await updateRolePermissions(currentRole.value.id, permIds)
    ElMessage.success(`「${currentRole.value.roleName}」权限已保存（${permIds.length} 项）`)
    // 重新拉取一次，确认服务端实际落库结果
    await selectRole(currentRole.value)
  } catch (error) {
    showError(error, '权限保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadRoles(), loadPermissions()])
})
</script>

<style scoped>
.role-permission {
  display: flex;
  flex-direction: column;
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

.role-layout {
  display: grid;
  grid-template-columns: 270px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.role-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 12px;
  min-height: 120px;
  /* 角色较多时在面板内滚动，避免把整页拉长 */
  max-height: calc(100vh - 260px);
  overflow-y: auto;
  padding-right: 2px;
}

.role-item {
  display: block;
  width: 100%;
  padding: 8px 10px;
  text-align: left;
  border: 1px solid var(--app-border);
  border-radius: 8px;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
  font-family: inherit;
  box-sizing: border-box;
}

.role-item:hover {
  border-color: var(--app-primary);
}

.role-item:focus-visible {
  outline: 2px solid var(--app-primary);
  outline-offset: 1px;
}

.role-item.active {
  border-color: var(--app-primary);
  background: var(--app-primary-light);
  box-shadow: 0 0 0 2px rgba(47, 107, 255, 0.08);
}

.role-item-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  line-height: 1.2;
  color: var(--app-text);
}

.role-name {
  font-size: 13px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-code {
  margin-top: 3px;
  font-size: 12px;
  line-height: 1.3;
  color: var(--app-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.perm-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.perm-tip {
  margin: 6px 0 0;
}

.perm-tree {
  padding: 8px 4px;
  border-top: 1px solid var(--app-border);
}

.perm-tree.is-readonly {
  pointer-events: none;
  opacity: 0.78;
}

.tree-node {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.node-label {
  color: var(--app-text);
}

.node-code {
  font-size: 12px;
  color: var(--app-text-muted);
  font-family: 'JetBrains Mono', Consolas, monospace;
}

.node-tag {
  flex-shrink: 0;
}

.perm-tree :deep(.el-tree-node__content) {
  height: 34px;
}

@media (max-width: 1100px) {
  .role-layout {
    grid-template-columns: 1fr;
  }

  .role-list {
    max-height: 320px;
  }
}
</style>
