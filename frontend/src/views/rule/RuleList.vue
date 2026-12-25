<template>
  <div class="rule-list">
    <header class="page-head">
      <div>
        <h1>规则引擎</h1>
        <p>维护审核规则、可视化条件组合与风险分值，提交审批时按可视化条件执行规则并写入执行日志；费用标准页签维护限额标准数据，供「费用标准」类规则匹配</p>
      </div>
      <div class="head-actions">
        <el-button :icon="Refresh" @click="refreshCurrent">刷新</el-button>
        <el-button
          v-if="canEdit && activeTab === 'rules'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建规则
        </el-button>
      </div>
    </header>

    <section class="panel rule-panel">
      <el-tabs v-model="activeTab" class="rule-tabs" @tab-change="handleTabChange">
        <!-- 规则列表 -->
        <el-tab-pane label="规则列表" name="rules">
          <div class="toolbar">
            <el-input
              v-model.trim="ruleQuery.ruleCode"
              placeholder="规则编码"
              clearable
              style="width: 160px"
              @keyup.enter="handleRuleSearch"
            />
            <el-input
              v-model.trim="ruleQuery.ruleName"
              placeholder="规则名称"
              clearable
              style="width: 190px"
              @keyup.enter="handleRuleSearch"
            />
            <el-select
              v-model="ruleQuery.ruleCategory"
              placeholder="规则分类"
              clearable
              style="width: 140px"
            >
              <el-option
                v-for="item in dictStore.options('RuleCategory')"
                :key="item.code"
                :label="item.label"
                :value="item.code"
              />
            </el-select>
            <el-select v-model="ruleQuery.status" placeholder="状态" clearable style="width: 110px">
              <el-option
                v-for="item in dictStore.options('EnableStatus')"
                :key="item.code"
                :label="item.label"
                :value="item.code"
              />
            </el-select>
            <div class="toolbar-actions">
              <el-button type="primary" :icon="Search" @click="handleRuleSearch">查询</el-button>
              <el-button :icon="RefreshLeft" @click="handleRuleReset">重置</el-button>
            </div>
          </div>

          <el-table
            v-loading="ruleLoading"
            :data="ruleRows"
            row-key="id"
            stripe
            border
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="暂无规则"
          >
            <el-table-column prop="ruleCode" label="规则编码" width="110">
              <template #default="{ row }">
                <span class="mono">{{ row.ruleCode }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="ruleName" label="规则名称" min-width="190" show-overflow-tooltip />
            <el-table-column label="规则分类" width="110" align="center">
              <template #default="{ row }">
                {{ dictStore.label('RuleCategory', row.ruleCategory) }}
              </template>
            </el-table-column>
            <el-table-column label="适用类型" width="110" align="center">
              <template #default="{ row }">{{ claimTypeText(row.claimType) }}</template>
            </el-table-column>
            <el-table-column label="命中动作" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="actionTagType(row.action)" effect="light" size="small">
                  {{ dictStore.label('RuleAction', row.action) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="riskScore" label="风险分" width="85" align="center" />
            <el-table-column prop="priority" label="优先级" width="85" align="center" />
            <el-table-column prop="version" label="版本" width="75" align="center">
              <template #default="{ row }">v{{ row.version ?? 1 }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-switch
                  :model-value="row.status === 0"
                  :disabled="!canEdit"
                  inline-prompt
                  active-text="启用"
                  inactive-text="停用"
                  @change="(val) => handleStatusChange(row, val)"
                />
              </template>
            </el-table-column>
            <el-table-column prop="description" label="规则说明" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ row.description || '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="130" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openDetail(row, 'view')">
                  查看
                </el-button>
                <el-button
                  v-if="canEdit"
                  link
                  type="primary"
                  size="small"
                  @click="openDetail(row, 'edit')"
                >
                  编辑
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-bar">
            <el-pagination
              v-model:current-page="ruleQuery.pageNum"
              v-model:page-size="ruleQuery.pageSize"
              :total="ruleTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              background
              @size-change="handleRuleSearch"
              @current-change="loadRules"
            />
          </div>
        </el-tab-pane>

        <!-- 执行日志 -->
        <el-tab-pane label="执行日志" name="logs">
          <div class="toolbar">
            <el-input
              v-model.trim="logQuery.keyword"
              placeholder="规则编码 / 名称 / 报销单号 / 批次号"
              clearable
              style="width: 260px"
              @keyup.enter="handleLogSearch"
            />
            <el-select v-model="logQuery.hitFlag" placeholder="命中结果" clearable style="width: 120px">
              <el-option
                v-for="item in dictStore.options('HitFlag')"
                :key="item.code"
                :label="item.label"
                :value="item.code"
              />
            </el-select>
            <el-select v-model="logQuery.action" placeholder="命中动作" clearable style="width: 120px">
              <el-option
                v-for="item in dictStore.options('RuleAction')"
                :key="item.code"
                :label="item.label"
                :value="item.code"
              />
            </el-select>
            <div class="toolbar-actions">
              <el-button type="primary" :icon="Search" @click="handleLogSearch">查询</el-button>
              <el-button :icon="RefreshLeft" @click="handleLogReset">重置</el-button>
            </div>
          </div>

          <el-table
            v-loading="logLoading"
            :data="logRows"
            row-key="id"
            stripe
            border
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="暂无执行日志（提交报销单通过审批校验后生成）"
          >
            <el-table-column prop="executeTime" label="执行时间" width="170" align="center" />
            <el-table-column prop="batchNo" label="批次号" width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.batchNo || '-' }}</template>
            </el-table-column>
            <el-table-column label="报销单" width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.claimNo || (row.claimId ? `#${row.claimId}` : '-') }}</template>
            </el-table-column>
            <el-table-column prop="ruleCode" label="规则编码" width="100" />
            <el-table-column prop="ruleName" label="规则名称" min-width="170" show-overflow-tooltip />
            <el-table-column label="版本" width="70" align="center">
              <template #default="{ row }">v{{ row.ruleVersion ?? 1 }}</template>
            </el-table-column>
            <el-table-column label="命中" width="85" align="center">
              <template #default="{ row }">
                <el-tag :type="row.hitFlag === 1 ? 'danger' : 'info'" effect="light" size="small">
                  {{ dictStore.label('HitFlag', row.hitFlag) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="动作" width="85" align="center">
              <template #default="{ row }">
                <el-tag :type="actionTagType(row.action)" effect="plain" size="small">
                  {{ dictStore.label('RuleAction', row.action) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="riskScore" label="风险分" width="80" align="center" />
            <el-table-column label="校验对象" width="130" align="center">
              <template #default="{ row }">
                {{ dictStore.label('TargetType', row.targetType) }}
                <span v-if="row.targetId">#{{ row.targetId }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="actualValue" label="实际值" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.actualValue || '-' }}</template>
            </el-table-column>
            <el-table-column prop="expectValue" label="期望值" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.expectValue || '-' }}</template>
            </el-table-column>
            <el-table-column prop="message" label="提示信息" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">{{ row.message || '-' }}</template>
            </el-table-column>
            <el-table-column label="耗时" width="85" align="center">
              <template #default="{ row }">{{ row.costMs ?? 0 }} ms</template>
            </el-table-column>
          </el-table>

          <div class="pagination-bar">
            <el-pagination
              v-model:current-page="logQuery.pageNum"
              v-model:page-size="logQuery.pageSize"
              :total="logTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              background
              @size-change="handleLogSearch"
              @current-change="loadLogs"
            />
          </div>
        </el-tab-pane>

        <!-- 费用标准 -->
        <el-tab-pane label="费用标准" name="standards" lazy>
          <StandardList ref="standardRef" embedded />
        </el-tab-pane>
      </el-tabs>
    </section>

    <!-- 规则查看 / 新建 / 编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="980px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="104px"
        :disabled="readOnly"
      >
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="规则编码" prop="ruleCode">
              <el-input v-model.trim="form.ruleCode" placeholder="如 R009" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规则名称" prop="ruleName">
              <el-input v-model.trim="form.ruleName" placeholder="如 差旅住宿超标校验" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="规则分类" prop="ruleCategory">
              <el-select v-model="form.ruleCategory" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('RuleCategory')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="适用类型" prop="claimType">
              <el-select v-model="form.claimType" style="width: 100%">
                <el-option label="全部" :value="0" />
                <el-option
                  v-for="item in dictStore.options('ClaimType')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="命中动作" prop="action">
              <el-select v-model="form.action" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('RuleAction')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="风险分值" prop="riskScore">
              <el-input-number
                v-model="form.riskScore"
                :min="0"
                :max="1000"
                :step="5"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="优先级" prop="priority">
              <el-input-number
                v-model="form.priority"
                :min="0"
                :max="9999"
                :step="10"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio :value="0">启用</el-radio>
                <el-radio :value="1">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="阈值金额" prop="thresholdAmount">
              <el-input-number
                v-model="form.thresholdAmount"
                :min="0"
                :step="100"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="非金额阈值" prop="thresholdValue">
              <el-input
                v-model.trim="form.thresholdValue"
                placeholder="如 90、3（天数/张数）"
                maxlength="64"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="涉及字段" prop="fieldScope">
              <el-input
                v-model.trim="form.fieldScope"
                placeholder="规则涉及字段清单，逗号分隔，如 invoice.invoice_no, claim.total_amount"
                maxlength="255"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="规则说明" prop="description">
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="2"
                maxlength="500"
                show-word-limit
                placeholder="规则说明 / 业务依据"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">可视化条件</el-divider>
        <div class="cond-head">
          <span class="text-small text-muted">
            同组条件按「组内逻辑」组合；组按条件组序号依次求值，保存时全量覆盖旧条件
          </span>
          <el-button
            v-if="!readOnly"
            type="primary"
            plain
            size="small"
            :icon="Plus"
            @click="addCondition"
          >
            添加条件
          </el-button>
        </div>
        <el-table
          :data="form.conditions"
          border
          size="small"
          empty-text="暂无条件，点击右上角「添加条件」"
          class="cond-table"
        >
          <el-table-column label="组" width="72" align="center">
            <template #default="{ row }">
              <el-input-number v-model="row.groupNo" :min="1" :max="99" :controls="false" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="字段名" min-width="180">
            <template #default="{ row }">
              <el-select
                v-model="row.fieldName"
                filterable
                allow-create
                default-first-option
                placeholder="选择或输入字段"
                size="small"
                style="width: 100%"
                @change="() => handleFieldChange(row)"
              >
                <el-option
                  v-for="item in RULE_FIELDS"
                  :key="item.value"
                  :label="`${item.value}（${item.label}）`"
                  :value="item.value"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="字段中文名" width="120">
            <template #default="{ row }">
              <el-input v-model.trim="row.fieldLabel" size="small" placeholder="展示用" maxlength="64" />
            </template>
          </el-table-column>
          <el-table-column label="运算符" width="120">
            <template #default="{ row }">
              <el-select v-model="row.operator" size="small" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('RuleOperator')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="比较值" min-width="130">
            <template #default="{ row }">
              <el-input
                v-model.trim="row.fieldValue"
                size="small"
                :disabled="row.operator === 'not_null'"
                :placeholder="row.operator === 'not_null' ? '无需填写' : 'between/in 用逗号分隔'"
                maxlength="255"
              />
            </template>
          </el-table-column>
          <el-table-column label="值类型" width="95">
            <template #default="{ row }">
              <el-select v-model="row.valueType" size="small" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('ValueType')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="组内逻辑" width="90">
            <template #default="{ row }">
              <el-select v-model="row.logicType" size="small" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('LogicType')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="排序" width="72" align="center">
            <template #default="{ row }">
              <el-input-number v-model="row.sortNo" :min="0" :max="999" :controls="false" size="small" />
            </template>
          </el-table-column>
          <el-table-column v-if="!readOnly" label="操作" width="64" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" size="small" @click="removeCondition($index)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-divider content-position="left">表达式配置（仅作说明，不参与求值）</el-divider>
        <p class="text-small text-muted expr-tip">
          规则求值仅按上方「可视化条件」执行（支持引用 item.occur_date、standard.limit_amount、claim_history.invoice_no、now - 90d 等上下文值）；表达式与条件 JSON 仅作说明保留。
        </p>
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="执行表达式" prop="expression">
              <el-input
                v-model="form.expression"
                type="textarea"
                :rows="3"
                placeholder="如 #claim.totalAmount > 5000 或 #dateDiff(#invoice.invoiceDate, #now) > 90"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="条件 JSON" prop="conditionJson">
              <el-input
                v-model="form.conditionJson"
                type="textarea"
                :rows="2"
                placeholder='可选，复杂可视化配置 JSON，如 {"logic":"AND","items":[...]}'
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">{{ readOnly ? '关闭' : '取消' }}</el-button>
        <el-button v-if="!readOnly" type="primary" :loading="saving" @click="submitForm">
          {{ isEdit ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'

import {
  createRule,
  getRule,
  pageRuleLogs,
  pageRules,
  toggleRule,
  updateRule
} from '@/api/base'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import StandardList from '@/views/standard/StandardList.vue'

const dictStore = useDictStore()
const userStore = useUserStore()

const canEdit = computed(() => userStore.hasPermission('rule:edit'))
const activeTab = ref('rules')
const standardRef = ref(null)

const ACTION_TAG = { 1: 'success', 2: 'warning', 3: 'danger' }
const actionTagType = (action) => ACTION_TAG[action] || 'info'

function claimTypeText(code) {
  return code === 0 || code === null || code === undefined
    ? '全部'
    : dictStore.label('ClaimType', code)
}

/* ----------------------------- 规则列表 ----------------------------- */

const ruleLoading = ref(false)
const ruleRows = ref([])
const ruleTotal = ref(0)
const ruleQuery = reactive({
  pageNum: 1,
  pageSize: 10,
  ruleCode: '',
  ruleName: '',
  ruleCategory: null,
  status: null
})

async function loadRules() {
  ruleLoading.value = true
  try {
    const data = await pageRules({ ...ruleQuery })
    ruleRows.value = data?.records || []
    ruleTotal.value = data?.total || 0
  } catch (error) {
    ruleRows.value = []
    ruleTotal.value = 0
    showError(error, '规则列表加载失败')
  } finally {
    ruleLoading.value = false
  }
}

function handleRuleSearch() {
  ruleQuery.pageNum = 1
  loadRules()
}

function handleRuleReset() {
  ruleQuery.ruleCode = ''
  ruleQuery.ruleName = ''
  ruleQuery.ruleCategory = null
  ruleQuery.status = null
  handleRuleSearch()
}

/* ----------------------------- 执行日志 ----------------------------- */

const logLoading = ref(false)
const logRows = ref([])
const logTotal = ref(0)
const logQuery = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  hitFlag: null,
  action: null
})

async function loadLogs() {
  logLoading.value = true
  try {
    const data = await pageRuleLogs({ ...logQuery })
    logRows.value = data?.records || []
    logTotal.value = data?.total || 0
  } catch (error) {
    logRows.value = []
    logTotal.value = 0
    showError(error, '执行日志加载失败')
  } finally {
    logLoading.value = false
  }
}

function handleLogSearch() {
  logQuery.pageNum = 1
  loadLogs()
}

function handleLogReset() {
  logQuery.keyword = ''
  logQuery.hitFlag = null
  logQuery.action = null
  handleLogSearch()
}

function handleTabChange(name) {
  if (name === 'logs') loadLogs()
  else if (name === 'rules') loadRules()
}

function refreshCurrent() {
  if (activeTab.value === 'logs') loadLogs()
  else if (activeTab.value === 'standards') standardRef.value?.refresh()
  else loadRules()
}

/* ----------------------------- 查看 / 新建 / 编辑 ----------------------------- */

const RULE_FIELDS = [
  { value: 'invoice.invoice_no', label: '发票号码', valueType: 2 },
  { value: 'invoice.invoice_type', label: '发票类型', valueType: 4 },
  { value: 'invoice.invoice_date', label: '开票日期', valueType: 3 },
  { value: 'invoice.verify_status', label: '核验状态', valueType: 1 },
  { value: 'invoice.ocr_status', label: '识别状态', valueType: 1 },
  { value: 'claim.total_amount', label: '报销单总金额', valueType: 1 },
  { value: 'claim.claim_type', label: '报销类型', valueType: 4 },
  { value: 'claim.invoice_count', label: '发票张数', valueType: 1 },
  { value: 'claim.same_day_serial_count', label: '同日连号发票数', valueType: 1 },
  { value: 'item.expense_type', label: '费用类型', valueType: 4 },
  { value: 'item.amount', label: '明细金额', valueType: 1 },
  { value: 'item.occur_date', label: '发生日期', valueType: 3 },
  { value: 'item.city', label: '发生城市', valueType: 2 },
  { value: 'standard.limit_amount', label: '标准限额', valueType: 1 },
  { value: 'standard.exceed_ratio', label: '标准上浮比例(%)', valueType: 1 },
  { value: 'standard.limit_unit', label: '限额单位', valueType: 4 }
]

const dialogVisible = ref(false)
const readOnly = ref(false)
const isEdit = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

const newCondition = (sortNo) => ({
  groupNo: 1,
  fieldName: '',
  fieldLabel: '',
  operator: 'eq',
  fieldValue: '',
  valueType: 1,
  logicType: 1,
  sortNo
})

const emptyForm = () => ({
  ruleCode: '',
  ruleName: '',
  ruleCategory: 1,
  claimType: 0,
  action: 3,
  riskScore: 0,
  priority: 100,
  status: 0,
  thresholdAmount: 0,
  thresholdValue: '',
  fieldScope: '',
  description: '',
  expression: '',
  conditionJson: '',
  conditions: []
})

const form = reactive(emptyForm())

const dialogTitle = computed(() => {
  if (readOnly.value) return '规则详情'
  return isEdit.value ? '编辑规则' : '新建规则'
})

const formRules = {
  ruleCode: [
    { required: true, message: '请输入规则编码', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: '规则编码需为 2 ~ 32 位字母、数字、下划线或短横线',
      trigger: 'blur'
    }
  ],
  ruleName: [
    { required: true, message: '请输入规则名称', trigger: 'blur' },
    { max: 64, message: '规则名称不能超过 64 个字符', trigger: 'blur' }
  ],
  ruleCategory: [{ required: true, message: '请选择规则分类', trigger: 'change' }],
  claimType: [{ required: true, message: '请选择适用类型', trigger: 'change' }],
  action: [{ required: true, message: '请选择命中动作', trigger: 'change' }]
}

function resetForm() {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function addCondition() {
  const nextSort = form.conditions.reduce((max, item) => Math.max(max, item.sortNo || 0), 0) + 1
  const groupNo = form.conditions.length ? form.conditions[form.conditions.length - 1].groupNo || 1 : 1
  form.conditions.push({ ...newCondition(nextSort), groupNo })
}

function removeCondition(index) {
  form.conditions.splice(index, 1)
}

function handleFieldChange(row) {
  const matched = RULE_FIELDS.find((item) => item.value === row.fieldName)
  if (!matched) return
  row.fieldLabel = matched.label
  row.valueType = matched.valueType
}

function openCreate() {
  readOnly.value = false
  isEdit.value = false
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

async function openDetail(row, mode) {
  try {
    const data = await getRule(row.id)
    readOnly.value = mode === 'view'
    isEdit.value = mode === 'edit'
    editingId.value = row.id
    resetForm()
    Object.assign(form, {
      ruleCode: data.ruleCode || '',
      ruleName: data.ruleName || '',
      ruleCategory: data.ruleCategory ?? 1,
      claimType: data.claimType ?? 0,
      action: data.action ?? 3,
      riskScore: data.riskScore ?? 0,
      priority: data.priority ?? 100,
      status: data.status ?? 0,
      thresholdAmount: Number(data.thresholdAmount || 0),
      thresholdValue: data.thresholdValue || '',
      fieldScope: data.fieldScope || '',
      description: data.description || '',
      expression: data.expression || '',
      conditionJson: data.conditionJson || '',
      conditions: (data.conditions || []).map((item, idx) => ({
        groupNo: item.groupNo ?? 1,
        fieldName: item.fieldName || '',
        fieldLabel: item.fieldLabel || '',
        operator: item.operator || 'eq',
        fieldValue: item.fieldValue || '',
        valueType: item.valueType ?? 1,
        logicType: item.logicType ?? 1,
        sortNo: item.sortNo ?? idx + 1
      }))
    })
    dialogVisible.value = true
  } catch (error) {
    showError(error, '规则详情加载失败')
  }
}

function buildPayload() {
  return {
    ruleCode: form.ruleCode,
    ruleName: form.ruleName,
    ruleCategory: form.ruleCategory,
    claimType: form.claimType ?? 0,
    expression: form.expression,
    conditionJson: form.conditionJson,
    fieldScope: form.fieldScope,
    thresholdAmount: Number(form.thresholdAmount || 0),
    thresholdValue: form.thresholdValue,
    action: form.action,
    riskScore: Number(form.riskScore || 0),
    priority: Number(form.priority || 0),
    status: form.status ?? 0,
    description: form.description,
    conditions: form.conditions.map((item, idx) => ({
      groupNo: Number(item.groupNo || 1),
      fieldName: item.fieldName,
      fieldLabel: item.fieldLabel,
      operator: item.operator,
      fieldValue: item.operator === 'not_null' ? '' : item.fieldValue,
      valueType: Number(item.valueType || 1),
      logicType: Number(item.logicType || 1),
      sortNo: Number.isFinite(Number(item.sortNo)) ? Number(item.sortNo) : idx + 1
    }))
  }
}

function validateConditions() {
  if (!form.conditions.length) {
    ElMessage.warning('请至少配置一条可视化条件（规则求值仅按可视化条件执行）')
    return false
  }
  for (let i = 0; i < form.conditions.length; i += 1) {
    const row = form.conditions[i]
    if (!row.fieldName) {
      ElMessage.warning(`第 ${i + 1} 条条件请选择或填写字段名`)
      return false
    }
    if (!row.operator) {
      ElMessage.warning(`第 ${i + 1} 条条件请选择运算符`)
      return false
    }
    if (row.operator !== 'not_null' && !String(row.fieldValue || '').trim()) {
      ElMessage.warning(`第 ${i + 1} 条条件需要填写比较值`)
      return false
    }
  }
  return true
}

async function submitForm() {
  if (saving.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!validateConditions()) return

  saving.value = true
  try {
    if (isEdit.value) {
      await updateRule(editingId.value, buildPayload())
      ElMessage.success('规则已更新，版本号已递增')
    } else {
      await createRule(buildPayload())
      ElMessage.success('规则已创建')
    }
    dialogVisible.value = false
    await loadRules()
  } catch (error) {
    showError(error, isEdit.value ? '保存失败' : '创建失败')
  } finally {
    saving.value = false
  }
}

async function handleStatusChange(row, enabled) {
  const status = enabled ? 0 : 1
  if (status === 1) {
    try {
      await ElMessageBox.confirm(
        `停用后「${row.ruleName}」将不再参与规则执行，确认停用？`,
        '停用规则',
        { type: 'warning', confirmButtonText: '停用', cancelButtonText: '取消' }
      )
    } catch {
      await loadRules()
      return
    }
  }
  try {
    await toggleRule(row.id, status)
    ElMessage.success(status === 0 ? '已启用' : '已停用')
    await loadRules()
  } catch (error) {
    showError(error, '状态修改失败')
    await loadRules()
  }
}

onMounted(loadRules)
</script>

<style scoped>
.rule-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.head-actions {
  display: flex;
  gap: 10px;
}

.rule-tabs :deep(.el-tabs__header) {
  margin: 0;
  padding: 6px 20px 0;
}

.rule-tabs :deep(.el-tabs__content) {
  padding-top: 0;
}

.cond-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.expr-tip {
  margin: 0 0 12px;
}

.cond-table {
  width: 100%;
}

.cond-table :deep(.el-input-number) {
  width: 100%;
}
</style>
