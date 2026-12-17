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

    <input
      ref="invoiceFileRef"
      type="file"
      accept=".jpg,.jpeg,.png,.bmp,.webp,.tif,.tiff,.pdf,.ofd"
      style="display: none"
      @change="handleInvoiceFileChange"
    />

    <el-alert
      v-if="isEdit && (form.status === 2 || form.status === 6)"
      :title="form.auditSummary || (form.status === 2 ? '该报销单已被机审拦截，请修改后重新提交' : '该报销单已被审批驳回，请修改后重新提交')"
      :type="form.status === 2 ? 'error' : 'warning'"
      :closable="false"
      show-icon
      description="修改保存后单据回到草稿状态，可重新提交机审"
    />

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
              <el-button
                v-if="canUploadInvoice"
                :icon="Upload"
                :loading="invoiceUploading"
                @click="pickInvoiceFile"
              >
                上传发票
              </el-button>
              <el-button v-if="canUseInvoicePool" :icon="Tickets" @click="openInvoicePicker">
                选择发票
              </el-button>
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

            <el-table-column label="关联发票" width="170">
              <template #default="{ row }">
                <template v-if="row.invoiceNo">
                  <span>{{ row.invoiceNo }}</span>
                  <el-button
                    link
                    type="danger"
                    size="small"
                    style="margin-left: 6px"
                    @click="unlinkInvoice(row)"
                  >
                    解绑
                  </el-button>
                </template>
                <span v-else class="text-muted">无票</span>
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
          保存并提交机审
        </el-button>
      </div>
    </el-form>

    <!-- 从发票池选择 -->
    <el-dialog v-model="invoicePickerVisible" title="从发票池选择发票" width="780px" destroy-on-close>
      <div class="flex-between mb-16">
        <span class="text-small text-muted">仅展示未使用且 OCR 识别成功的发票</span>
        <el-button size="small" :loading="invoicePickerLoading" @click="loadInvoiceOptions">
          刷新
        </el-button>
      </div>
      <el-table
        v-loading="invoicePickerLoading"
        :data="invoiceOptions"
        border
        size="small"
        highlight-current-row
        max-height="360"
        empty-text="暂无可选发票"
        :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
        @current-change="onPickInvoice"
      >
        <el-table-column prop="invoiceNo" label="发票号码" width="190" />
        <el-table-column label="类型" width="140">
          <template #default="{ row }">{{ dictStore.label('InvoiceType', row.invoiceType) }}</template>
        </el-table-column>
        <el-table-column label="开票日期" width="110" align="center">
          <template #default="{ row }">{{ formatDate(row.invoiceDate) }}</template>
        </el-table-column>
        <el-table-column prop="sellerName" label="销售方" min-width="180" show-overflow-tooltip />
        <el-table-column label="价税合计" width="110" align="right">
          <template #default="{ row }">{{ formatAmount(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="核验" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="verifyStatusType(row.verifyStatus)" size="small" effect="plain">
              {{ dictStore.label('VerifyStatus', row.verifyStatus) }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="invoicePickerVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!pickedInvoice" @click="confirmPickInvoice">
          添加所选发票
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus, Tickets, Upload } from '@element-plus/icons-vue'

import { createClaim, getClaim, submitClaim, updateClaim } from '@/api/claim'
import { getInvoice, pageInvoices, uploadInvoice } from '@/api/invoice'
import { listCompanyOptions } from '@/api/system'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatAmount, formatDate, sumAmount } from '@/utils/format'
import { claimStatusType, isClaimEditable, verifyStatusType } from '@/utils/status'

const route = useRoute()
const router = useRouter()
const dictStore = useDictStore()
const userStore = useUserStore()

const formRef = ref(null)
const saving = ref('')
const companyLoading = ref(false)
const companyOptions = ref([])
const companyNoDataText = ref('加载中…')

const invoiceFileRef = ref(null)
const invoiceUploading = ref(false)
const invoicePickerVisible = ref(false)
const invoicePickerLoading = ref(false)
const invoiceOptions = ref([])
const pickedInvoice = ref(null)

const canUploadInvoice = computed(() => userStore.hasPermission('invoice:upload'))
const canUseInvoicePool = computed(() => userStore.hasPermission('invoice:view'))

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
  auditSummary: '',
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

/* ------------------------------ 发票关联 ------------------------------ */

function pickInvoiceFile() {
  invoiceFileRef.value?.click()
}

function unlinkInvoice(row) {
  row.invoiceId = 0
  row.invoiceNo = ''
}

/** 按发票货物名称 / 发票类型粗略推断费用类型 */
function guessExpenseType(inv) {
  const text = `${(inv.items || []).map((item) => item.goodsName || '').join(' ')} ${inv.sellerName || ''}`
  if (/住宿|酒店|宾馆/.test(text)) return 1
  if (/餐饮|餐费|食品/.test(text)) return 4
  if (/办公|耗材|文具|打印/.test(text)) return 5
  if (/通讯|话费|宽带|电信/.test(text)) return 7
  if (/出租|打车|滴滴|市内/.test(text)) return 3
  if (/交通|铁路|航空|客票|行程|高铁|火车/.test(text)) return 2
  if (inv.invoiceType === 4 || inv.invoiceType === 6) return 2
  if (inv.invoiceType === 5) return 3
  return 1
}

function buildInvoiceDescription(inv) {
  const names = (inv.items || [])
    .map((item) => item.goodsName)
    .filter(Boolean)
    .join('、')
  return (names || inv.sellerName || '').slice(0, 255)
}

function appendInvoiceItem(inv) {
  if (!inv || !inv.id) return false
  if (form.items.some((row) => Number(row.invoiceId) === Number(inv.id))) {
    ElMessage.warning('该发票已在费用明细中，请勿重复关联')
    return false
  }
  const item = createEmptyItem(form.items.length + 1)
  item.expenseType = guessExpenseType(inv)
  item.occurDate = inv.invoiceDate || ''
  item.amount = Number(inv.totalAmount) || 0
  item.taxAmount = Number(inv.taxAmount) || 0
  item.description = buildInvoiceDescription(inv)
  item.invoiceId = inv.id
  item.invoiceNo = inv.invoiceNo || ''

  const first = form.items[0]
  const firstIsEmpty =
    form.items.length === 1 &&
    !Number(first.invoiceId) &&
    !Number(first.amount) &&
    !first.description &&
    !first.occurDate &&
    !first.city
  if (firstIsEmpty) {
    form.items[0] = item
  } else {
    form.items.push(item)
  }
  form.items.forEach((row, idx) => {
    row.itemNo = idx + 1
  })
  return true
}

async function handleInvoiceFileChange(event) {
  const file = event.target?.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('发票文件不能超过 10MB')
    return
  }
  invoiceUploading.value = true
  try {
    const result = await uploadInvoice(file)
    if (result?.status === 2) {
      const inv = {
        id: result.invoiceId,
        invoiceNo: result.invoiceNo,
        invoiceDate: result.invoiceDate,
        totalAmount: result.totalAmount,
        taxAmount: result.taxAmount,
        sellerName: result.sellerName,
        items: result.items || []
      }
      if (appendInvoiceItem(inv)) {
        ElMessage.success('发票识别成功，已自动填充费用明细')
      }
    } else {
      ElMessage.warning(result?.message || '发票识别失败，请到发票池补录票面信息后再选择')
    }
  } catch (error) {
    showError(error, '发票上传失败')
  } finally {
    invoiceUploading.value = false
  }
}

async function openInvoicePicker() {
  invoicePickerVisible.value = true
  pickedInvoice.value = null
  await loadInvoiceOptions()
}

async function loadInvoiceOptions() {
  invoicePickerLoading.value = true
  try {
    const page = await pageInvoices({ pageNum: 1, pageSize: 100, useFlag: 0, ocrStatus: 2 })
    invoiceOptions.value = (page?.records || []).filter((row) => row.invoiceNo)
  } catch (error) {
    invoiceOptions.value = []
    showError(error, '可选用发票加载失败')
  } finally {
    invoicePickerLoading.value = false
  }
}

function onPickInvoice(row) {
  pickedInvoice.value = row || null
}

async function confirmPickInvoice() {
  if (!pickedInvoice.value) return
  try {
    const detail = await getInvoice(pickedInvoice.value.id)
    if (appendInvoiceItem(detail)) {
      invoicePickerVisible.value = false
      ElMessage.success('已添加发票明细')
    }
  } catch (error) {
    showError(error, '发票信息加载失败')
  }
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
      auditSummary: data.auditSummary || '',
      items: (data.items || []).map((item, idx) => ({ ...createEmptyItem(idx + 1), ...item }))
    })
    // 仅草稿 / 机审拦截 / 审批驳回可编辑，其余状态引导回详情（待审批需先撤回）
    if (!isClaimEditable(data.status)) {
      ElMessage.warning('当前状态不可编辑，待审批状态请先撤回为草稿')
      router.replace(`/claim/${id}`)
    }
  } catch (error) {
    ElMessage.error(error?.message || '报销单加载失败')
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
    totalAmount: totalAmount.value,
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
        `共 ${form.items.length} 条明细，金额合计 ${formatAmount(totalAmount.value)}。提交后系统将自动执行规则机审，确认提交？`,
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

    if (mode === 'submit') {
      try {
        const result = await submitClaim(saved.id)
        ElMessage.success(
          result?.auditResult === 3
            ? '已提交，机审命中规则被拦截，请查看审核结论'
            : '已提交，机审完成'
        )
      } catch (error) {
        // 草稿已保存成功，提交失败时仍跳转详情便于重试
        showError(error, '保存成功，但提交失败')
      }
    } else {
      ElMessage.success('草稿已保存')
    }
    router.push(saved?.id ? `/claim/${saved.id}` : '/claim')
  } catch (error) {
    showError(error, '保存失败')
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
