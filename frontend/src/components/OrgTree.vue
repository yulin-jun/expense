<template>
  <div class="org-tree-panel">
    <div class="org-tree-head">
      <span class="org-tree-title">{{ title }}</span>
      <el-button v-if="showAll" link type="primary" size="small" @click="selectAll">全部</el-button>
    </div>

    <el-input
      v-model="filterText"
      size="small"
      clearable
      placeholder="搜索公司 / 部门"
      class="org-tree-search"
    />

    <el-scrollbar max-height="560px">
      <el-tree
        ref="treeRef"
        :data="nodes"
        node-key="key"
        :props="{ label: 'name', children: 'children' }"
        :default-expanded-keys="expandedKeys"
        :filter-node-method="filterNode"
        :expand-on-click-node="false"
        highlight-current
        empty-text="暂无可查看的组织"
        @node-click="handleClick"
      >
        <template #default="{ data }">
          <span class="org-node" :class="data.type">
            <el-icon :size="14">
              <OfficeBuilding v-if="data.type === 'company'" />
              <Folder v-else />
            </el-icon>
            <span class="org-node-name">{{ data.name }}</span>
            <el-tag v-if="data.status === 1" size="small" type="info" effect="plain" class="org-node-tag">
              停用
            </el-tag>
          </span>
        </template>
      </el-tree>
    </el-scrollbar>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { Folder, OfficeBuilding } from '@element-plus/icons-vue'

const props = defineProps({
  /** 公司 → 部门 多级树节点 */
  nodes: { type: Array, default: () => [] },
  /** 面板标题 */
  title: { type: String, default: '组织结构' },
  /** 是否显示「全部」按钮（筛选场景使用；机构管理页隐藏） */
  showAll: { type: Boolean, default: true }
})
const emit = defineEmits(['select'])

const treeRef = ref(null)
const filterText = ref('')

/** 默认展开全部节点，保证公司下的部门直接可见 */
const expandedKeys = computed(() => {
  const keys = []
  const walk = (list) => {
    (list || []).forEach((item) => {
      if (item.children?.length) {
        keys.push(item.key)
        walk(item.children)
      }
    })
  }
  walk(props.nodes)
  return keys
})

watch(filterText, (value) => treeRef.value?.filter(value))
// 数据刷新后清理过滤词，避免树被旧关键字隐藏
watch(
  () => props.nodes,
  () => {
    filterText.value = ''
  }
)

function filterNode(value, data) {
  if (!value) return true
  return (data.name || '').includes(value)
}

function handleClick(data) {
  emit('select', { ...data })
}

/** 清除高亮（不触发 select 事件，供父组件重置筛选用） */
function clearCurrent() {
  treeRef.value?.setCurrentKey(null)
  filterText.value = ''
}

/** 高亮指定节点（刷新树后恢复选中） */
function setCurrent(key) {
  treeRef.value?.setCurrentKey(key)
}

/** 顶部「全部」：清除高亮并通知父组件加载全部可见数据 */
function selectAll() {
  clearCurrent()
  emit('select', null)
}

defineExpose({ clearCurrent, setCurrent })
</script>

<style scoped>
.org-tree-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px 12px;
}

.org-tree-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 4px;
}

.org-tree-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text);
}

.org-node {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  font-size: 13px;
}

.org-node.company {
  font-weight: 600;
  color: var(--app-text);
}

.org-node.dept {
  color: var(--app-text-secondary);
}

.org-node .el-icon {
  color: var(--app-primary);
  flex: 0 0 auto;
}

.org-node-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.org-node-tag {
  flex: 0 0 auto;
  height: 18px;
  padding: 0 5px;
  font-size: 11px;
}

.org-tree-panel :deep(.el-tree) {
  background: transparent;
  font-size: 13px;
}

.org-tree-panel :deep(.el-tree-node__content) {
  height: 34px;
  border-radius: 6px;
}

.org-tree-panel :deep(.el-tree-node.is-current > .el-tree-node__content) {
  background: var(--app-primary-light);
}
</style>
