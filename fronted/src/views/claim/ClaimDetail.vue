<template>
  <div class="claim-detail">
    <header class="page-head">
      <div class="head-left">
        <el-button :icon="ArrowLeft" text @click="router.push('/claim')">返回</el-button>
        <div>
          <h1>报销单详情</h1>
          <p>{{ claim?.claimNo || `#${claimId}` }}</p>
        </div>
      </div>

      <div v-if="claim" class="head-right">
        <el-tag :type="claimStatusType(claim.status)" effect="light" size="large">
          {{ dictStore.label('ClaimStatus', claim.status) }}
        </el-tag>
        <el-button
          v-if="isClaimEditable(claim.status) && canEdit"
          type="primary"
          plain
          :icon="Edit"
          @click="router.push(`/claim/${claim.id}/edit`)"
        >
          编辑
        </el-button>
        <el-button
          v-if="isClaimWithdrawable(claim.status) && canSubmit"
          type="warning"
          plain
          :icon="RefreshLeft"
          :loading="acting"
          @click="handleWithdraw"
        >
          撤回
        </el-button>
        <el-button
          v-if="!isClaimFinished(claim.status) && canVoid"
          type="warning"
          plain
          :icon="CircleClose"
          :loading="acting"
          @click="handleVoid"
        >
          作废
        </el-button>
        <el-button
          v-if="isClaimEditable(claim.status) && canDelete"
          type="danger"
          plain
          :icon="Delete"
          :loading="acting"
          @click="handleDelete"
        >
          删除
        </el-button>
      </div>
    </header>

    <el-alert
      v-if="claim && claim.status === 3"
      title="已提交，当前等待审批（审批流程暂未开放）；如需调整明细或发票，可点击「撤回」回到草稿后修改"
      type="info"
      :closable="false"
      show-icon
    />

    <el-alert
      v-if="loadError"
      :title="loadError"
      type="warning"
      :closable="false"
      show-icon
    />

    <template v-if="claim">
      <!-- 基本信息 -->
      <section class="panel">
        <div class="panel-body">
          <span class="panel-title">基本信息</span>

          <el-descriptions :column="3" border class="mt-16">
            <el-descriptions-item label="报销单号">{{ claim.claimNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="报销人">{{ claim.applicantName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="报销类型">
              {{ dictStore.label('ClaimType', claim.claimType) }}
            </el-descriptions-item>
            <el-descriptions-item label="报销事由" :span="3">
              {{ claim.title || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="事由说明" :span="3">
              {{ claim.reason || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="提交时间">
              {{ formatDate(claim.submitTime, true) }}
            </el-descriptions-item>
            <el-descriptions-item label="审批完成时间">
              {{ formatDate(claim.finishTime, true) }}
            </el-descriptions-item>
            <el-descriptions-item label="付款时间">
              {{ formatDate(claim.payTime, true) }}
            </el-descriptions-item>
          </el-descriptions>
        </div>
      </section>

      <!-- 金额信息 -->
      <section class="panel">
        <div class="panel-body">
          <span class="panel-title">金额信息</span>

          <div class="metric-grid mt-16">
            <div class="metric">
              <span class="metric-label">报销金额</span>
              <span class="metric-value">{{ formatAmount(claim.totalAmount) }}</span>
            </div>
            <div class="metric">
              <span class="metric-label">发票张数</span>
              <span class="metric-value">{{ claim.invoiceCount ?? (claim.invoices || []).length }}</span>
            </div>
          </div>
        </div>
      </section>

      <!-- 费用明细 -->
      <section class="panel">
        <div class="panel-body">
          <span class="panel-title">费用明细</span>

          <el-table
            :data="claim.items || []"
            border
            size="small"
            class="mt-16"
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="无费用明细"
          >
            <el-table-column label="#" type="index" width="46" align="center" />
            <el-table-column label="费用类型" width="120">
              <template #default="{ row }">
                {{ dictStore.label('ExpenseType', row.expenseType) }}
              </template>
            </el-table-column>
            <el-table-column label="发生日期" width="120" align="center">
              <template #default="{ row }">{{ formatDate(row.occurDate) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="120" align="right">
              <template #default="{ row }">
                <span class="amount">{{ formatNumber(row.amount) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="税额" width="110" align="right">
              <template #default="{ row }">{{ formatNumber(row.taxAmount) }}</template>
            </el-table-column>
            <el-table-column label="发生城市" width="100" align="center">
              <template #default="{ row }">{{ row.city || '-' }}</template>
            </el-table-column>
            <el-table-column label="费用说明" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.description || '-' }}</template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 发票附件 -->
      <section class="panel">
        <div class="panel-body">
          <span class="panel-title">发票附件（{{ (claim.invoices || []).length }} 张）</span>

          <el-table
            :data="claim.invoices || []"
            border
            size="small"
            class="mt-16"
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="无发票"
          >
            <el-table-column label="#" type="index" width="46" align="center" />
            <el-table-column label="核验状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="row.verifyStatus === 1 ? 'success' : 'warning'" size="small" effect="plain">
                  {{ dictStore.label('VerifyStatus', row.verifyStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发票号码" width="190">
              <template #default="{ row }">{{ row.invoiceNo || '未识别' }}</template>
            </el-table-column>
            <el-table-column label="发票类型" width="160">
              <template #default="{ row }">{{ dictStore.label('InvoiceType', row.invoiceType) }}</template>
            </el-table-column>
            <el-table-column label="开票日期" width="120" align="center">
              <template #default="{ row }">{{ formatDate(row.invoiceDate) }}</template>
            </el-table-column>
            <el-table-column label="说明" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">
                {{ row.remark || (row.duplicateFlag === 1 ? '疑似重复发票' : '-') }}
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 规则校验记录 -->
      <section v-if="(claim.ruleLogs || []).length" class="panel">
        <div class="panel-body">
          <span class="panel-title">规则校验记录（{{ claim.ruleLogs.length }} 条）</span>

          <el-table
            :data="claim.ruleLogs"
            border
            size="small"
            class="mt-16"
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="暂无规则校验记录"
          >
            <el-table-column label="规则" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="mono">{{ row.ruleCode }}</span> {{ row.ruleName }}
              </template>
            </el-table-column>
            <el-table-column label="命中" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.hitFlag === 1 ? 'danger' : 'info'" size="small" effect="light">
                  {{ dictStore.label('HitFlag', row.hitFlag) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="动作" width="80" align="center">
              <template #default="{ row }">
                <el-tag
                  :type="row.action === 3 ? 'danger' : row.action === 2 ? 'warning' : 'success'"
                  size="small"
                  effect="plain"
                >
                  {{ dictStore.label('RuleAction', row.action) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="riskScore" label="风险分" width="80" align="center" />
            <el-table-column label="校验对象" width="120" align="center">
              <template #default="{ row }">
                {{ dictStore.label('TargetType', row.targetType)
                }}{{ row.targetId ? ` #${row.targetId}` : '' }}
              </template>
            </el-table-column>
            <el-table-column prop="actualValue" label="实际值" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ row.actualValue || '-' }}</template>
            </el-table-column>
            <el-table-column prop="expectValue" label="期望值" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.expectValue || '-' }}</template>
            </el-table-column>
            <el-table-column prop="message" label="提示信息" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ row.message || '-' }}</template>
            </el-table-column>
            <el-table-column label="执行时间" width="165" align="center">
              <template #default="{ row }">{{ formatDate(row.executeTime, true) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 审批轨迹 -->
      <section class="panel">
        <div class="panel-body">
          <span class="panel-title">审批轨迹</span>

          <el-timeline v-if="trail.length" class="mt-16">
            <el-timeline-item
              v-for="node in trail"
              :key="node.id"
              :timestamp="formatDate(node.createTime, true)"
              :type="node.result === 1 ? 'success' : 'danger'"
            >
              <strong>{{ node.nodeName || '审批节点' }}</strong>
              <span class="text-muted text-small"> · {{ node.approverName || '-' }}</span>
              <p class="text-small text-secondary mt-8">{{ node.opinion || '无审批意见' }}</p>
            </el-timeline-item>
          </el-timeline>

          <el-empty v-else :image-size="70" description="暂无审批记录（审批流程暂未开放）" />
        </div>
      </section>
    </template>

    <section v-else-if="loading" class="panel">
      <div class="panel-body">
        <el-skeleton :rows="6" animated />
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, CircleClose, Delete, Edit, RefreshLeft } from '@element-plus/icons-vue'

import { getApprovalTrail } from '@/api/approval'
import { deleteClaim, getClaim, voidClaim, withdrawClaim } from '@/api/claim'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatAmount, formatDate, formatNumber } from '@/utils/format'
import {
  claimStatusType,
  isClaimEditable,
  isClaimFinished,
  isClaimWithdrawable
} from '@/utils/status'

const route = useRoute()
const router = useRouter()
const dictStore = useDictStore()
const userStore = useUserStore()

const loading = ref(false)
const acting = ref(false)
const claim = ref(null)
const trail = ref([])
const loadError = ref('')

const claimId = computed(() => Number(route.params.id))
const canEdit = computed(() => userStore.hasPermission('claim:edit'))
const canSubmit = computed(
  () => userStore.hasPermission('claim:edit') || userStore.hasPermission('claim:add')
)
const canDelete = computed(() => userStore.hasPermission('claim:delete'))
const canVoid = computed(
  () => userStore.hasPermission('claim:edit') || userStore.hasPermission('claim:delete')
)

async function loadDetail() {
  loading.value = true
  loadError.value = ''

  try {
    claim.value = await getClaim(claimId.value)
  } catch (error) {
    claim.value = null
    loadError.value = error?.message || '报销单加载失败'
  } finally {
    loading.value = false
  }

  if (!claim.value) return

  try {
    const data = await getApprovalTrail(claimId.value)
    trail.value = Array.isArray(data) ? data : []
  } catch {
    // 审批流程暂未开放，轨迹接口缺失时静默忽略
    trail.value = []
  }
}

async function handleWithdraw() {
  try {
    await ElMessageBox.confirm(
      '撤回后单据回到草稿状态，可修改明细并重新提交，确认撤回？',
      '撤回报销单',
      { type: 'warning', confirmButtonText: '撤回', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  acting.value = true
  try {
    await withdrawClaim(claimId.value)
    ElMessage.success('已撤回为草稿，可继续修改')
    await loadDetail()
  } catch (error) {
    showError(error, '撤回失败')
  } finally {
    acting.value = false
  }
}

async function handleVoid() {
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
  acting.value = true
  try {
    await voidClaim(claimId.value, reason)
    ElMessage.success('已作废')
    await loadDetail()
  } catch (error) {
    showError(error, '作废失败')
  } finally {
    acting.value = false
  }
}

async function handleDelete() {
  try {
    await ElMessageBox.confirm(
      '删除后明细与关联发票将被释放，确认删除该报销单？',
      '删除报销单',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  acting.value = true
  try {
    await deleteClaim(claimId.value)
    ElMessage.success('已删除')
    router.replace('/claim')
  } catch (error) {
    showError(error, '删除失败')
  } finally {
    acting.value = false
  }
}

onMounted(loadDetail)
</script>

<style scoped>
.claim-detail {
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

.head-left {
  display: flex;
  align-items: flex-start;
  gap: 8px;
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
  font-family: 'JetBrains Mono', Consolas, monospace;
}

.head-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 14px;
}

.metric {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px 16px;
  background: #f8fafd;
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius);
}

.metric-label {
  font-size: 12.5px;
  color: var(--app-text-muted);
}

.metric-value {
  font-size: 17px;
  font-weight: 600;
  color: var(--app-text);
  font-variant-numeric: tabular-nums;
}
</style>
