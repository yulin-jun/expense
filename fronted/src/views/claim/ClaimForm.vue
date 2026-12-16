<template>
  <div class="claim-form">
    <header class="page-head">
      <div class="head-left">
        <el-button :icon="ArrowLeft" text @click="goBack">返回</el-button>
        <div>
          <h1>{{ isEdit ? '编辑报销单' : '新建报销单' }}</h1>
          <p>{{ isEdit ? `单号：${form.claimNo || '-'}` : '保存草稿后可继续修改，提交后进入规则机审' }}</p>
        </div>
      </div>
      <el-tag v-if="isEdit" :type="claimStatusType(form.status)" effect="light">
        {{ dictStore.label('ClaimStatus', form.status) }}
      </el-tag>
    </header>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-width="96px"
      label-position="right"
      scroll-to-error
    >
      <!-- 基本信息 -->
      <section class="panel">
        <div class="panel-body">
          <div class="flex-between mb-16">
            <span class="panel-title">基本信息</span>
            <span class="text-small text-muted">带 * 为必填</span>
          </div>

          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="报销事由" prop="title">
                <el-input
                  v-model.trim="form.title"
                  maxlength="128"
                  show-word-limit
                  placeholder="如：2026 年 11 月上海客户拜访差旅费"
                />
              </el-form-item>
            </el-col>

            <el-col :span="12">
              <el-form-item label="报销类型" prop="claimType">
                <el-select v-model="form.claimType" placeholder="请选择报销类型" style="width: 100%">
                  <el-option
                    v-for="item in dictStore.options('ClaimType')"
                    :key="item.code"
                    :label="item.label"
                    :value="item.code"
                  />
                </el-select>
              </el-form-item>
            </el-col>

            <el-col :span="12">
              <el-form-item label="归属公司" prop="companyId">
                <el-select
                  v-model="form.companyId"
                  placeholder="请选择归属公司"
                  filterable
                  :loading="companyLoading"
                  :no-data-text="companyNoDataText"
                  style="width: 100%"
                >
                  <el-option
                    v-for="item in companyOptions"
                    :key="item.id"
                    :label="item.companyName"
                    :value="item.id"
                  />
                </el-select>
              </el-form-item>
            </el-col>

            <el-col :span="12">
              <el-form-item label="报销人">
                <el-input :model-value="userStore.displayName" disabled />
              </el-form-item>
            </el-col>

            <el-col :span="24">
              <el-form-item label="事由说明">
                <el-input
                  v-model="form.reason"
                  type="textarea"
                  :rows="3"
                  maxlength="500"
                  show-word-limit
                  placeholder="补充说明费用发生的背景、参与人员等，供审批人判断合理性"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
      </section>

      <!-- 费用明细 -->
      <section class="panel">
        <div class="panel-body">
          <div class="flex-between mb-16">
            <span class="panel-title">费用明细</span>
            <div class="flex" style="gap: 8px">
              <el-tooltip content="发票识别接口就绪后将支持上传自动填充票面字段" placement="top">
                <el-button :icon="Upload" disabled>上传发票</el-button>
              </el-tooltip>
              <el-button type="primary" plain :icon="Plus" @click="addItem">添加明细</el-button>
            </div>
          </div>

          <el-table
            :data="form.items"
            border
            size="small"
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="请添加至少一条费用明细"
          >
            <el-table-column label="#" type="index" width="46" align="center" />

            <el-table-column label="费用类型" width="130">
              <template #default="{ row }">
                <el-select v-model="row.expenseType" size="small" placeholder="请选择">
                  <el-option
                    v-for="item in dictStore.options('ExpenseType')"
                    :key="item.code"
                    :label="item.label"
                    :value="item.code"
                  />
                </el-select>
              </template>
            </el-table-column>

            <el-table-column label="发生日期" width="150">
              <template #default="{ row }">
                <el-date-picker
                  v-model="row.occurDate"
                  type="date"
                  size="small"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                  style="width: 100%"
                />
              </template>
            </el-table-column>

            <el-table-column label="金额(元)" width="130">
              <template #default="{ row }">
                <el-input-number
                  v-model="row.amount"
                  size="small"
                  :min="0"
                  :precision="2"
                  :step="10"
                  :controls="false"
                  style="width: 100%"
                />
              </template>
            </el-table-column>

            <el-table-column label="税额(元)" width="120">
              <template #default="{ row }">
                <el-input-number
                  v-model="row.taxAmount"
                  size="small"
                  :min="0"
                  :precision="2"
                  :controls="false"
                  style="width: 100%"
                />
              </template>
            </el-table-column>

            <el-table-column label="发生城市" width="120">
              <template #default="{ row }">
                <el-input v-model.trim="row.city" size="small" placeholder="如 上海" maxlength="64" />
              </template>
            </el-table-column>

            <el-table-column label="费用说明" min-width="180">
              <template #default="{ row }">
                <el-input
                  v-model.trim="row.description"
                  size="small"
                  maxlength="255"
                  placeholder="如 住宿 2 晚 / 高铁二等座"
                />
              </template>
            </el-table-column>

            <el-table-column label="操作" width="70" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" size="small" @click="removeItem($index)">
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="summary-bar">
            <div class="summary-item">
              <span class="label">明细条数</span>
              <span class="value">{{ form.items.length }}</span>
            </div>
            <div class="summary-item">
              <span class="label">金额合计</span>
              <span class="value">{{ formatAmount(totalAmount) }}</span>
            </div>
            <div class="summary-item">
              <span class="label">税额合计</span>
              <span class="value">{{ formatAmount(totalTax) }}</span>
            </div>
          </div>
        </div>
      </section>

      <!-- 操作 -->
      <div class="form-actions">
        <el-button @click="goBack">取消</el-button>
        <el-button :loading="saving === 'draft'" @click="handleSave('draft')">保存草稿</el-button>
        <el-button
          type="primary"
          :loading="saving === 'submit'"
          @click="handleSave('submit')"
        >
          保存并提交审批
        </el-button>
      </div>
    </el-form>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus, Upload } from '@element-plus/icons-vue'

import { createClaim, getClaim, updateClaim } from '@/api/claim'
import { listCompanyOptions } from '@/api/system'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatAmount, sumAmount } from '@/utils/format'
import { claimStatusType } from '@/utils/status'

const route = useRoute()
const router = useRouter()
const dictStore = useDictStore()
const userStore = useUserStore()

const formRef = ref(null)
const saving = ref('')
const companyLoading = ref(false)
const companyOptions = ref([])
const companyNoDataText = ref('加载中…')

const claimId = computed(() => (route.params.id ? Number(route.params.id) : null))
const isEdit = computed(() => Boolean(claimId.value))

/** 明细默认行 */
const createEmptyItem = (index = 1) => ({
  itemNo: index,
  expenseType: 1,
  occurDate: '',
  amount: 0,
  taxAmount: 0,
  city: '',
  description: '',
  invoiceId: 0,
  invoiceNo: ''
})

const form = reactive({
  id: null,
  claimNo: '',
  status: 0,
  title: '',
  claimType: 1,
  companyId: null,
  reason: '',
  items: [createEmptyItem()]
})

const rules = {
  title: [
    { required: true, message: '请填写报销事由', trigger: 'blur' },
    { min: 4, max: 128, message: '报销事由长度为 4 ~ 128 个字符', trigger: 'blur' }
  ],
  claimType: [{ required: true, message: '请选择报销类型', trigger: 'change' }],
  companyId: [{ required: true, message: '请选择归属公司', trigger: 'change' }]
}

const totalAmount = computed(() => sumAmount(form.items, (row) => row.amount))
const totalTax = computed(() => sumAmount(form.items, (row) => row.taxAmount))

function addItem() {
  form.items.push(createEmptyItem(form.items.length + 1))
}

function removeItem(index) {
  form.items.splice(index, 1)
  if (form.items.length === 0) addItem()
  form.items.forEach((item, idx) => {
    item.itemNo = idx + 1
  })
}

function goBack() {
  router.push('/claim')
}

async function loadCompanies() {
  companyLoading.value = true
  try {
    const list = await listCompanyOptions()
    companyOptions.value = Array.isArray(list) ? list : []
    companyNoDataText.value = '暂无可选公司'
    // 新建报销默认归属当前账号所在公司
    if (!isEdit.value && !form.companyId) {
      const ownCompanyId = userStore.profile?.companyId
      if (ownCompanyId && companyOptions.value.some((item) => item.id === ownCompanyId)) {
        form.companyId = ownCompanyId
      }
    }
  } catch {
    companyOptions.value = []
    companyNoDataText.value = '公司接口待接入'
  } finally {
    companyLoading.value = false
  }
}

async function loadClaim(id) {
  try {
    const data = await getClaim(id)
    Object.assign(form, {
      id: data.id,
      claimNo: data.claimNo,
      status: data.status,
      title: data.title,
      claimType: data.claimType,
      companyId: data.companyId || null,
      reason: data.reason || '',
      items: (data.items || []).map((item, idx) => ({ ...createEmptyItem(idx + 1), ...item }))
    })
  } catch (error) {
    // 后端 ClaimController 尚未提供时，编辑态无法取数，直接退回列表，避免展示半空表单
    ElMessage.warning(error?.status === 404 ? '报销单接口尚未接入，暂时无法编辑已有单据' : error?.message)
    router.replace('/claim')
  }
}

/**
 * 提交前的业务校验：报销金额必须为正、必须存在费用明细
 */
function validateBusiness() {
  if (!form.items.length) {
    ElMessage.warning('请至少添加一条费用明细')
    return false
  }

  const invalid = form.items.find((row) => !row.expenseType || !(Number(row.amount) > 0))
  if (invalid) {
    ElMessage.warning('每条明细都需选择费用类型，且金额大于 0')
    return false
  }

  return true
}

function buildPayload() {
  return {
    title: form.title,
    claimType: form.claimType,
    companyId: form.companyId || 0,
    reason: form.reason,
    totalAmount,
    items: form.items.map((row, idx) => ({
      itemNo: idx + 1,
      expenseType: row.expenseType,
      occurDate: row.occurDate || null,
      amount: Number(row.amount) || 0,
      taxAmount: Number(row.taxAmount) || 0,
      city: row.city,
      description: row.description,
      invoiceId: row.invoiceId || 0,
      invoiceNo: row.invoiceNo || ''
    }))
  }
}

async function handleSave(mode) {
  if (saving.value || !formRef.value) return

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!validateBusiness()) return

  if (mode === 'submit') {
    try {
      await ElMessageBox.confirm(
        `共 ${form.items.length} 条明细，金额合计 ${formatAmount(totalAmount.value)}。提交后将自动机审并进入审批流程，确认提交？`,
        '提交报销单',
        { type: 'warning', confirmButtonText: '提交', cancelButtonText: '再检查一下' }
      )
    } catch {
      return
    }
  }

  saving.value = mode
  try {
    const payload = buildPayload()
    const saved = isEdit.value
      ? await updateClaim(claimId.value, payload)
      : await createClaim(payload)

    ElMessage.success(mode === 'submit' ? '已提交，正在执行规则机审' : '草稿已保存')
    router.push(saved?.id ? `/claim/${saved.id}` : '/claim')
  } catch (error) {
    showError(error, mode === 'submit' ? '提交失败' : '保存失败')
  } finally {
    saving.value = ''
  }
}

onMounted(() => {
  loadCompanies()
  if (claimId.value) loadClaim(claimId.value)
})
</script>

<style scoped>
.claim-form {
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
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding: 16px 20px;
  margin-bottom: 8px;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius-lg);
  position: sticky;
  bottom: 0;
  box-shadow: 0 -2px 12px rgba(15, 23, 42, 0.05);
}

.claim-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.claim-form :deep(.el-input-number .el-input__inner) {
  text-align: left;
}
</style>
