<template>
  <div class="claim-list">
    <header class="page-head">
      <div>
        <h1>我的报销</h1>
        <p>
          共 {{ total }} 张报销单，本页金额合计
          <span class="amount">{{ formatAmount(totalAmount) }}</span>
        </p>
      </div>
      <el-button
        v-if="userStore.hasPermission('claim:add')"
        type="primary"
        :icon="Plus"
        @click="router.push('/claim/create')"
      >
        新建报销单
      </el-button>
    </header>

    <section class="panel">
      <!-- 查询条件 -->
      <div class="toolbar">
        <el-input
          v-model.trim="query.claimNo"
          placeholder="报销单号"
          clearable
          style="width: 180px"
          @keyup.enter="handleSearch"
        />

        <el-select
          v-model="query.status"
          placeholder="单据状态"
          clearable
          style="width: 140px"
        >
          <el-option
            v-for="item in dictStore.options('ClaimStatus')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>

        <el-select
          v-model="query.claimType"
          placeholder="报销类型"
          clearable
          style="width: 140px"
        >
          <el-option
            v-for="item in dictStore.options('ClaimType')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>

        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="提交起始日"
          end-placeholder="提交截止日"
          value-format="YYYY-MM-DD"
          style="width: 260px"
        />

        <div class="toolbar-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
        </div>
      </div>

      <!-- 列表 -->
      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        stripe
        border
        :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
        empty-text="暂无报销单"
      >
        <el-table-column prop="claimNo" label="报销单号" width="170">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openDetail(row)">
              {{ row.claimNo || '-' }}
            </el-link>
          </template>
        </el-table-column>

        <el-table-column prop="title" label="报销事由" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.title || '-' }}
          </template>
        </el-table-column>

        <el-table-column label="报销类型" width="110" align="center">
          <template #default="{ row }">
            {{ dictStore.label('ClaimType', row.claimType) }}
          </template>
        </el-table-column>

        <el-table-column label="报销金额" width="130" align="right">
          <template #default="{ row }">
            <span class="amount">{{ formatNumber(row.totalAmount) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="发票" width="80" align="center">
          <template #default="{ row }">
            {{ row.invoiceCount ?? 0 }} 张
          </template>
        </el-table-column>

        <el-table-column label="单据状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="claimStatusType(row.status)" size="small" effect="light">
              {{ dictStore.label('ClaimStatus', row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="机审结论" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="auditResultType(row.auditResult)" size="small" effect="plain">
              {{ dictStore.label('AuditResult', row.auditResult) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="风险等级" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="riskLevelType(row.riskLevel)" size="small" effect="plain">
              {{ dictStore.label('RiskLevel', row.riskLevel) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="提交时间" width="160" align="center">
          <template #default="{ row }">
            <span class="text-small">{{ formatDate(row.submitTime, true) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="230" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="isClaimEditable(row.status) && userStore.hasPermission('claim:edit')"
              link
              type="primary"
              size="small"
              @click="router.push(`/claim/${row.id}/edit`)"
            >
              编辑
            </el-button>
            <el-button
              v-if="row.status === 0 && canSubmit"
              link
              type="success"
              size="small"
              @click="handleSubmit(row)"
            >
              提交
            </el-button>
            <el-button
              v-if="isClaimWithdrawable(row.status) && canSubmit"
              link
              type="warning"
              size="small"
              @click="handleWithdraw(row)"
            >
              撤回
            </el-button>
            <el-button
              v-if="isClaimEditable(row.status) && userStore.hasPermission('claim:delete')"
              link
              type="danger"
              size="small"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
            <el-button
              v-if="!isClaimFinished(row.status) && canVoid"
              link
              type="warning"
              size="small"
              @click="handleVoid(row)"
            >
              作废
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
          @current-change="loadClaims"
        />
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshLeft, Search } from '@element-plus/icons-vue'

import { deleteClaim, pageClaims, submitClaim, voidClaim, withdrawClaim } from '@/api/claim'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatAmount, formatDate, formatNumber, sumAmount } from '@/utils/format'
import {
  auditResultType,
  claimStatusType,
  isClaimEditable,
  isClaimFinished,
  isClaimWithdrawable,
  riskLevelType
} from '@/utils/status'

const router = useRouter()
const dictStore = useDictStore()
const userStore = useUserStore()
const canSubmit = computed(
  () => userStore.hasPermission('claim:edit') || userStore.hasPermission('claim:add')
)
const canVoid = computed(
  () => userStore.hasPermission('claim:edit') || userStore.hasPermission('claim:delete')
)

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const dateRange = ref([])

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  claimNo: '',
  status: null,
  claimType: null
})

const totalAmount = computed(() => sumAmount(rows.value, (row) => row.totalAmount))

async function loadClaims() {
  loading.value = true
  try {
    const params = {
      ...query,
      startDate: dateRange.value?.[0],
      endDate: dateRange.value?.[1]
    }

    const page = await pageClaims(params)
    rows.value = page?.records ?? []
    total.value = Number(page?.total ?? 0)
  } catch (error) {
    rows.value = []
    total.value = 0
    showError(error, '报销单列表加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadClaims()
}

function handleReset() {
  query.claimNo = ''
  query.status = null
  query.claimType = null
  dateRange.value = []
  handleSearch()
}

function openDetail(row) {
  router.push(`/claim/${row.id}`)
}

async function handleSubmit(row) {
  try {
    await ElMessageBox.confirm(
      `提交后系统将自动执行规则机审，命中拦截规则将退回修改。确认提交「${row.claimNo}」？`,
      '提交报销单',
      { type: 'warning', confirmButtonText: '提交', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  try {
    await submitClaim(row.id)
    ElMessage.success('已提交，正在执行机审')
    loadClaims()
  } catch (error) {
    showError(error, '提交失败')
  }
}

async function handleWithdraw(row) {
  try {
    await ElMessageBox.confirm(
      `撤回后「${row.claimNo}」将回到草稿状态，可修改明细并重新提交机审，确认撤回？`,
      '撤回报销单',
      { type: 'warning', confirmButtonText: '撤回', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  try {
    await withdrawClaim(row.id)
    ElMessage.success('已撤回为草稿，可继续修改')
    loadClaims()
  } catch (error) {
    showError(error, '撤回失败')
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `删除后明细与关联发票将被释放，确认删除「${row.claimNo}」？`,
      '删除报销单',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  try {
    await deleteClaim(row.id)
    ElMessage.success('已删除')
    loadClaims()
  } catch (error) {
    showError(error, '删除失败')
  }
}

async function handleVoid(row) {
  let reason = ''

  try {
    const result = await ElMessageBox.prompt('请填写作废原因', '作废报销单', {
      confirmButtonText: '确认作废',
      cancelButtonText: '取消',
      inputPlaceholder: '作废原因（选填）',
      inputValidator: () => true
    })
    reason = result.value || ''
  } catch {
    return
  }

  try {
    await voidClaim(row.id, reason)
    ElMessage.success('已作废')
    loadClaims()
  } catch (error) {
    showError(error, '作废失败')
  }
}

onMounted(() => {
  loadClaims()
})
</script>

<style scoped>
.claim-list {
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

.empty-title {
  margin: 0 0 4px;
  font-size: 14px;
  color: var(--app-text-secondary);
}

.empty-block code {
  padding: 1px 5px;
  border-radius: 4px;
  background: #f1f4fb;
  font-family: 'JetBrains Mono', Consolas, monospace;
}

.claim-list :deep(.el-table) {
  border-left: none;
  border-right: none;
}

.claim-list :deep(.el-table__cell) {
  font-size: 13px;
}
</style>
