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
          v-if="isClaimEditable(claim.status)"
          type="primary"
          plain
          :icon="Edit"
          @click="router.push(`/claim/${claim.id}/edit`)"
        >
          编辑
        </el-button>
      </div>
    </header>

    <el-alert
      v-if="loadError"
      :title="loadError"
      type="warning"
      :closable="false"
      show-icon
      description="页面结构已按 GET /claim/{id} 契约完成，后端提供接口后本页将直接渲染真实数据。"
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

      <!-- 金额与机审 -->
      <section class="panel">
        <div class="panel-body">
          <span class="panel-title">金额与机审结论</span>

          <div class="metric-grid mt-16">
            <div class="metric">
              <span class="metric-label">报销金额</span>
              <span class="metric-value">{{ formatAmount(claim.totalAmount) }}</span>
            </div>
            <div class="metric">
              <span class="metric-label">发票金额</span>
              <span class="metric-value">{{ formatAmount(claim.invoiceAmount) }}</span>
            </div>
            <div class="metric">
              <span class="metric-label">发票张数</span>
              <span class="metric-value">{{ claim.invoiceCount ?? 0 }}</span>
            </div>
            <div class="metric">
              <span class="metric-label">机审结论</span>
              <span class="metric-value">
                <el-tag :type="auditResultType(claim.auditResult)" size="small">
                  {{ dictStore.label('AuditResult', claim.auditResult) }}
                </el-tag>
              </span>
            </div>
            <div class="metric">
              <span class="metric-label">风险等级</span>
              <span class="metric-value">
                <el-tag :type="riskLevelType(claim.riskLevel)" size="small">
                  {{ dictStore.label('RiskLevel', claim.riskLevel) }}
                </el-tag>
              </span>
            </div>
            <div class="metric">
              <span class="metric-label">风险评分 / 命中规则</span>
              <span class="metric-value">
                {{ claim.riskScore ?? 0 }} 分 / {{ claim.hitRuleCount ?? 0 }} 条
              </span>
            </div>
          </div>

          <el-alert
            v-if="claim.auditSummary"
            :title="claim.auditSummary"
            type="info"
            :closable="false"
            show-icon
            class="mt-16"
          />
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
            <el-table-column label="发票号码" width="150">
              <template #default="{ row }">{{ row.invoiceNo || '无票' }}</template>
            </el-table-column>
            <el-table-column label="费用说明" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.description || '-' }}</template>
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

          <el-empty v-else :image-size="70" description="暂无审批记录" />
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
import { ArrowLeft, Edit } from '@element-plus/icons-vue'

import { getApprovalTrail } from '@/api/approval'
import { getClaim } from '@/api/claim'
import { useDictStore } from '@/stores/dict'
import { formatAmount, formatDate, formatNumber } from '@/utils/format'
import { auditResultType, claimStatusType, isClaimEditable, riskLevelType } from '@/utils/status'

const route = useRoute()
const router = useRouter()
const dictStore = useDictStore()

const loading = ref(false)
const claim = ref(null)
const trail = ref([])
const loadError = ref('')

const claimId = computed(() => Number(route.params.id))

async function loadDetail() {
  loading.value = true
  loadError.value = ''

  try {
    claim.value = await getClaim(claimId.value)
  } catch (error) {
    claim.value = null
    loadError.value =
      error?.status === 404
        ? '报销单接口尚未接入（GET /claim/{id}）'
        : error?.message || '报销单加载失败'
  } finally {
    loading.value = false
  }

  try {
    const data = await getApprovalTrail(claimId.value)
    trail.value = Array.isArray(data) ? data : []
  } catch {
    // 审批轨迹属于附属信息，接口缺失时静默忽略
    trail.value = []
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
