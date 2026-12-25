<template>
  <div class="claim-form">
    <header class="page-head">
      <div class="head-left">
        <el-button :icon="ArrowLeft" text @click="goBack">返回</el-button>
        <div>
          <h1>{{ isEdit ? '编辑报销单' : '新建报销单' }}</h1>
          <p>{{ isEdit ? `单号：${form.claimNo || '-'}` : '保存后可继续修改，提交审批请前往「我的报销」操作' }}</p>
        </div>
      </div>
      <el-tag v-if="isEdit" :type="claimStatusType(form.status)" effect="light">
        {{ dictStore.label('ClaimStatus', form.status) }}
      </el-tag>
    </header>

    <input
      ref="invoiceFileRef"
      type="file"
      multiple
      accept=".jpg,.jpeg,.png,.bmp,.webp,.tif,.tiff,.pdf,.ofd"
      style="display: none"
      @change="handleInvoiceFileChange"
    />

    <el-alert
      v-if="isEdit && form.status === 6"
      title="该报销单已被审批驳回，请修改后重新提交"
      type="warning"
      :closable="false"
      show-icon
      description="修改保存后单据回到草稿状态，可前往「我的报销」重新提交审批"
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
                <el-select
                  v-model="form.claimType"
                  placeholder="请选择报销类型"
                  style="width: 100%"
                  @change="refreshAllHints"
                >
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
                <el-select
                  v-model="row.expenseType"
                  size="small"
                  placeholder="请选择"
                  @change="scheduleHint(row, 0)"
                >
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
                <el-input
                  v-model.trim="row.city"
                  size="small"
                  placeholder="如 上海"
                  maxlength="64"
                  @input="scheduleHint(row)"
                />
              </template>
            </el-table-column>

            <el-table-column label="标准提示" min-width="190">
              <template #default="{ row }">
                <span v-if="row._hintLoading" class="text-small text-muted">匹配中…</span>
                <template v-else-if="row._hint">
                  <span v-if="row._hint.limitUnit === 4" class="text-small text-muted">
                    按实报销，不限额
                  </span>
                  <template v-else>
                    <el-tag
                      :type="isOverStandard(row) ? 'danger' : 'success'"
                      size="small"
                      effect="light"
                    >
                      {{ isOverStandard(row) ? '已超标' : '符合标准' }}
                    </el-tag>
                    <div class="hint-text" :title="row._hint.standardName">
                      当前标准 {{ standardText(row) }}
                    </div>
                  </template>
                </template>
                <span v-else class="text-small text-muted">
                  {{ row.city ? '未匹配到标准' : '填写城市后匹配标准' }}
                </span>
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

      <!-- 发票附件 -->
      <section class="panel">
        <div class="panel-body">
          <div class="flex-between mb-16">
            <span class="panel-title">发票附件</span>
            <el-button
              v-if="canUploadInvoice"
              :icon="Upload"
              :loading="invoiceUploading"
              @click="pickInvoiceFile"
            >
              上传发票
            </el-button>
          </div>
          <div class="text-small text-muted mb-16">
            支持一次选择多张发票，保存报销单时仅上传文件，保存成功后由后端后台识别（仅识别发票号码、发票类型、开票日期），不阻塞保存；提交审批时校验核验状态与重复报销，识别失败或发票已报销将不允许提交。
          </div>
          <el-table
            :data="invoiceRows"
            border
            size="small"
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
            empty-text="暂无发票，请点击「上传发票」"
          >
            <el-table-column label="#" type="index" width="46" align="center" />
            <el-table-column label="核验状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.kind === 'pending'" type="info" size="small" effect="plain">待上传</el-tag>
                <el-tag v-else :type="row.verifyStatus === 1 ? 'success' : 'warning'" size="small" effect="plain">
                  {{ dictStore.label('VerifyStatus', row.verifyStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发票号码 / 文件" width="190" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.kind === 'pending'" class="text-muted">{{ row.name }}</span>
                <span v-else>{{ row.invoiceNo || '未识别' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="发票类型" width="150">
              <template #default="{ row }">
                {{ row.kind === 'pending' ? '-' : dictStore.label('InvoiceType', row.invoiceType) }}
              </template>
            </el-table-column>
            <el-table-column label="开票日期" width="120" align="center">
              <template #default="{ row }">
                {{ row.kind === 'pending' ? '-' : formatDate(row.invoiceDate) }}
              </template>
            </el-table-column>
            <el-table-column label="说明" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.kind === 'pending'">{{ row.name }}</span>
                <span v-else>{{ row.remark || (row.duplicateFlag === 1 ? '疑似重复发票' : '-') }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="removeInvoiceRow(row)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 操作 -->
      <div class="form-actions">
        <el-button @click="goBack">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">提交</el-button>
      </div>
    </el-form>

  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Plus, Upload } from '@element-plus/icons-vue'

import { createClaim, getClaim, updateClaim } from '@/api/claim'
import { getStandardHint } from '@/api/base'
import { uploadInvoice } from '@/api/invoice'
import { listCompanyOptions } from '@/api/system'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatAmount, formatDate, sumAmount } from '@/utils/format'
import { claimStatusType, isClaimEditable } from '@/utils/status'

const route = useRoute()
const router = useRouter()
const dictStore = useDictStore()
const userStore = useUserStore()

const formRef = ref(null)
const saving = ref(false)
const companyLoading = ref(false)
const companyOptions = ref([])
const companyNoDataText = ref('加载中…')

const invoiceFileRef = ref(null)
const invoiceUploading = ref(false)
const pendingFiles = ref([])
const existingInvoices = ref([])

const canUploadInvoice = computed(() => userStore.hasPermission('invoice:upload'))
const invoiceRows = computed(() => [
  ...existingInvoices.value.map((inv) => ({ ...inv, kind: 'saved', key: `saved-${inv.id}` })),
  ...pendingFiles.value.map((item) => ({ ...item, kind: 'pending', key: `pending-${item.uid}` }))
])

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
  _hint: null,
  _hintLoading: false,
  _hintKey: ''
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
  const row = createEmptyItem(form.items.length + 1)
  form.items.push(row)
  scheduleHint(row, 0)
}

function removeItem(index) {
  form.items.splice(index, 1)
  if (form.items.length === 0) addItem()
  form.items.forEach((item, idx) => {
    item.itemNo = idx + 1
  })
}

/* ------------------------------ 填单标准提示 ------------------------------ */

const hintTimers = new WeakMap()

/** 金额是否超出匹配到的标准限额（与 R005 规则口径一致：item.amount > standard.limit_amount） */
function isOverStandard(row) {
  const standard = row._hint
  if (!standard || standard.limitUnit === 4) return false
  return Number(row.amount || 0) > Number(standard.limitAmount || 0)
}

function standardText(row) {
  const standard = row._hint
  if (!standard) return ''
  const unit = dictStore.label('LimitUnit', standard.limitUnit)
  return `${Number(standard.limitAmount || 0).toFixed(2)} ${unit}`
}

function scheduleHint(row, delay = 350) {
  const timer = hintTimers.get(row)
  if (timer) clearTimeout(timer)
  row._hintKey = ''
  row._hintLoading = true
  hintTimers.set(
    row,
    setTimeout(() => {
      hintTimers.delete(row)
      fetchHint(row)
    }, delay)
  )
}

async function fetchHint(row) {
  const claimType = form.claimType
  const expenseType = row.expenseType
  const city = (row.city || '').trim()
  if (!claimType || !expenseType) {
    row._hint = null
    row._hintLoading = false
    return
  }
  const key = `${claimType}|${expenseType}|${city}`
  row._hintKey = key
  try {
    const standard = await getStandardHint({ claimType, expenseType, city })
    if (row._hintKey !== key) return
    row._hint = standard || null
  } catch {
    if (row._hintKey === key) row._hint = null
  } finally {
    if (row._hintKey === key) row._hintLoading = false
  }
}

function refreshAllHints() {
  form.items.forEach((row) => scheduleHint(row, 0))
}

function goBack() {
  router.push('/claim')
}

/* ------------------------------ 发票附件 ------------------------------ */

let pendingSeq = 1

function pickInvoiceFile() {
  invoiceFileRef.value?.click()
}

function removeInvoiceRow(row) {
  if (row.kind === 'pending') {
    pendingFiles.value = pendingFiles.value.filter((item) => item.uid !== row.uid)
  } else {
    existingInvoices.value = existingInvoices.value.filter((inv) => inv.id !== row.id)
  }
}

function handleInvoiceFileChange(event) {
  const files = Array.from(event.target?.files || [])
  event.target.value = ''
  if (!files.length) return
  for (const file of files) {
    if (file.size > 10 * 1024 * 1024) {
      ElMessage.warning(`「${file.name}」超过 10MB，已跳过`)
      continue
    }
    const exists = pendingFiles.value.some(
      (item) =>
        item.file.name === file.name &&
        item.file.size === file.size &&
        item.file.lastModified === file.lastModified
    )
    if (exists) {
      ElMessage.warning(`「${file.name}」已添加，请勿重复上传`)
      continue
    }
    pendingFiles.value.push({ uid: pendingSeq++, name: file.name, size: file.size, file })
  }
}

/** 逐个上传暂存的发票文件：后端只落库并返回 invoiceId，报销单保存成功后由后台线程识别 */
async function uploadPendingInvoices() {
  if (!pendingFiles.value.length) return
  invoiceUploading.value = true
  try {
    for (const item of [...pendingFiles.value]) {
      const result = await uploadInvoice(item.file)
      pendingFiles.value = pendingFiles.value.filter((row) => row.uid !== item.uid)
      if (result?.invoiceId) {
        existingInvoices.value.push({
          id: result.invoiceId,
          invoiceNo: result.invoiceNo,
          invoiceType: result.invoiceType,
          invoiceDate: result.invoiceDate,
          verifyStatus: result.verifyStatus ?? 0,
          duplicateFlag: 0,
          remark: ''
        })
      }
    }
  } finally {
    invoiceUploading.value = false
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
      items: (data.items || []).map((item, idx) => ({ ...createEmptyItem(idx + 1), ...item }))
    })
    existingInvoices.value = (data.invoices || []).map((inv) => ({ ...inv }))
    pendingFiles.value = []
    refreshAllHints()
    // 仅草稿 / 审批驳回可编辑，其余状态引导回详情（待审批需先撤回）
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
 * 保存前的业务校验：报销金额必须为正、必须存在费用明细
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
      description: row.description
    })),
    invoiceIds: existingInvoices.value.map((inv) => inv.id)
  }
}

/** 保存报销单（新建/修改），后端保存成功后触发发票识别线程，不提交审批 */
async function handleSave() {
  if (saving.value || !formRef.value) return

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!validateBusiness()) return

  saving.value = true
  try {
    if (pendingFiles.value.length) {
      try {
        await uploadPendingInvoices()
      } catch (error) {
        showError(error, '发票上传失败，报销单未保存')
        return
      }
    }

    const payload = buildPayload()
    if (isEdit.value) {
      await updateClaim(claimId.value, payload)
    } else {
      await createClaim(payload)
    }

    ElMessage.success('保存成功，发票识别已提交后台处理')
    router.push('/claim')
  } catch (error) {
    showError(error, '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  loadCompanies()
  if (claimId.value) loadClaim(claimId.value)
  else refreshAllHints()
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
  z-index: 20;
  box-shadow: 0 -2px 12px rgba(15, 23, 42, 0.05);
}

.claim-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.claim-form :deep(.el-input-number .el-input__inner) {
  text-align: left;
}

.hint-text {
  margin-top: 4px;
  font-size: 12px;
  color: var(--app-text-muted);
  line-height: 1.4;
}
</style>
