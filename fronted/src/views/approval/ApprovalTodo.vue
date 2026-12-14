<template>
  <div class="approval-todo">
    <header class="page-head">
      <div>
        <h1>审批中心</h1>
        <p>待我审批的报销单与历史审批记录</p>
      </div>
      <el-button :icon="Refresh" @click="loadCurrent">刷新</el-button>
    </header>

    <section class="panel">
      <el-tabs v-model="activeTab" class="approval-tabs" @tab-change="handleSearch">
        <el-tab-pane label="待我审批" name="todo" />
        <el-tab-pane label="我已审批" name="done" />
      </el-tabs>

      <div class="toolbar">
        <el-select
          v-model="query.claimType"
          placeholder="报销类型"
          clearable
          style="width: 150px"
        >
          <el-option
            v-for="item in dictStore.options('ClaimType')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>

        <el-select
          v-model="query.riskLevel"
          placeholder="风险等级"
          clearable
          style="width: 140px"
        >
          <el-option
            v-for="item in dictStore.options('RiskLevel')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>

        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        stripe
        border
        :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
        empty-text="暂无待办任务"
      >
        <el-table-column prop="claimNo" label="报销单号" width="170">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="router.push(`/claim/${row.id}`)">
              {{ row.claimNo || '-' }}
            </el-link>
          </template>
        </el-table-column>

        <el-table-column prop="applicantName" label="报销人" width="110" />
        <el-table-column prop="title" label="报销事由" min-width="200" show-overflow-tooltip />

        <el-table-column label="类型" width="110" align="center">
          <template #default="{ row }">{{ dictStore.label('ClaimType', row.claimType) }}</template>
        </el-table-column>

        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">
            <span class="amount">{{ formatNumber(row.totalAmount) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="风险" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="riskLevelType(row.riskLevel)" size="small" effect="plain">
              {{ dictStore.label('RiskLevel', row.riskLevel) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="当前节点" width="110" align="center">
          <template #default="{ row }">
            {{ row.currentNodeNo ? `第 ${row.currentNodeNo} 级` : '-' }}
          </template>
        </el-table-column>

        <el-table-column label="提交时间" width="160" align="center">
          <template #default="{ row }">
            <span class="text-small">{{ formatDate(row.submitTime, true) }}</span>
          </template>
        </el-table-column>

        <el-table-column v-if="activeTab === 'todo'" label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" size="small" @click="openAudit(row, 'approve')">
              通过
            </el-button>
            <el-button link type="danger" size="small" @click="openAudit(row, 'reject')">
              驳回
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="handleSearch"
          @current-change="loadCurrent"
        />
      </div>
    </section>

    <!-- 审批意见 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="460px" destroy-on-close>
      <p class="text-small text-secondary dialog-hint">
        {{ auditMode === 'approve' ? '确认通过后单据将流转至下一审批节点。' : '驳回后单据回到报销人处，可修改后重新提交。' }}
      </p>

      <el-input
        v-model="opinion"
        type="textarea"
        :rows="4"
        maxlength="255"
        show-word-limit
        :placeholder="auditMode === 'approve' ? '审批意见（选填）' : '驳回意见（必填）'"
      />

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button :type="auditMode === 'approve' ? 'success' : 'danger'" :loading="submitting" @click="submitAudit">
          {{ auditMode === 'approve' ? '确认通过' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'

import { approve, pageDone, pageTodo, reject } from '@/api/approval'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { formatDate, formatNumber } from '@/utils/format'
import { riskLevelType } from '@/utils/status'

const router = useRouter()
const dictStore = useDictStore()

const activeTab = ref('todo')
const loading = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  claimType: null,
  riskLevel: null
})

const dialogVisible = ref(false)
const auditMode = ref('approve')
const opinion = ref('')
const submitting = ref(false)
const currentRow = ref(null)

const dialogTitle = computed(() =>
  auditMode.value === 'approve' ? '审批通过' : '审批驳回'
)

async function loadCurrent() {
  loading.value = true
  try {
    const api = activeTab.value === 'todo' ? pageTodo : pageDone
    const page = await api(query)
    rows.value = page?.records ?? []
    total.value = Number(page?.total ?? 0)
  } catch (error) {
    rows.value = []
    total.value = 0
    // 404 时静默，页面空态已能表达「接口未接入」
    if (error?.status !== 404) showError(error, '待办加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadCurrent()
}

function handleReset() {
  query.claimType = null
  query.riskLevel = null
  handleSearch()
}

function openAudit(row, mode) {
  currentRow.value = row
  auditMode.value = mode
  opinion.value = ''
  dialogVisible.value = true
}

async function submitAudit() {
  if (submitting.value) return

  if (auditMode.value === 'reject' && !opinion.value.trim()) {
    ElMessage.warning('驳回必须填写审批意见')
    return
  }

  submitting.value = true
  try {
    const id = currentRow.value.id
    const payload = { opinion: opinion.value.trim() }

    if (auditMode.value === 'approve') {
      await approve(id, payload)
      ElMessage.success('已通过')
    } else {
      await reject(id, payload)
      ElMessage.success('已驳回')
    }

    dialogVisible.value = false
    loadCurrent()
  } catch (error) {
    showError(error, '审批操作失败')
  } finally {
    submitting.value = false
  }
}

onMounted(loadCurrent)
</script>

<style scoped>
.approval-todo {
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

.approval-tabs {
  padding: 0 20px;
  border-bottom: 1px solid var(--app-border);
}

.approval-tabs :deep(.el-tabs__header) {
  margin-bottom: 0;
}

.approval-tabs :deep(.el-tabs__item) {
  height: 46px;
  font-size: 14px;
}

.dialog-hint {
  margin: 0 0 12px;
  line-height: 1.7;
}

.approval-todo :deep(.el-table__cell) {
  font-size: 13px;
}
</style>
