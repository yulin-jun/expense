<template>
  <div class="invoice-pool">
    <header class="page-head">
      <div>
        <h1>发票池</h1>
        <p>上传发票自动 OCR 识别，支持票面校对、人工核验与重复报销校验</p>
      </div>
      <div class="flex" style="gap: 8px">
        <el-button :icon="Search" @click="handleDuplicateCheck">发票查重</el-button>
        <el-button
          v-if="canUpload"
          type="primary"
          :icon="Upload"
          :loading="uploading"
          @click="pickFile"
        >
          上传发票
        </el-button>
      </div>
    </header>

    <input
      ref="fileInputRef"
      type="file"
      accept=".jpg,.jpeg,.png,.bmp,.webp,.tif,.tiff,.pdf,.ofd"
      style="display: none"
      @change="handleFileChange"
    />

    <section class="panel">
      <div class="toolbar">
        <el-input
          v-model.trim="query.invoiceNo"
          placeholder="发票号码"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
        <el-select v-model="query.invoiceType" placeholder="发票类型" clearable style="width: 150px">
          <el-option
            v-for="item in dictStore.options('InvoiceType')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <el-select v-model="query.useFlag" placeholder="使用状态" clearable style="width: 130px">
          <el-option
            v-for="item in dictStore.options('UseFlag')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <el-select v-model="query.ocrStatus" placeholder="识别状态" clearable style="width: 130px">
          <el-option
            v-for="item in dictStore.options('OcrStatus')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <div class="toolbar-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        stripe
        border
        :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
        empty-text="暂无发票"
      >
        <el-table-column label="发票号码" width="190">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openDetail(row.id)">
              {{ row.invoiceNo || '未识别' }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column label="发票类型" width="150">
          <template #default="{ row }">
            {{ dictStore.label('InvoiceType', row.invoiceType) }}
          </template>
        </el-table-column>
        <el-table-column label="开票日期" width="120" align="center">
          <template #default="{ row }">{{ formatDate(row.invoiceDate) }}</template>
        </el-table-column>
        <el-table-column label="销售方" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.sellerName || '-' }}</template>
        </el-table-column>
        <el-table-column label="价税合计" width="130" align="right">
          <template #default="{ row }">
            <span class="amount">{{ formatAmount(row.totalAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="识别状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="ocrStatusType(row.ocrStatus)" size="small" effect="light">
              {{ dictStore.label('OcrStatus', row.ocrStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="核验状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="verifyStatusType(row.verifyStatus)" size="small" effect="plain">
              {{ dictStore.label('VerifyStatus', row.verifyStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="使用状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="useFlagType(row.useFlag)" size="small" effect="light">
              {{ dictStore.label('UseFlag', row.useFlag) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联报销单" width="160" align="center">
          <template #default="{ row }">
            {{ row.claimId > 0 ? row.claimNo || `#${row.claimId}` : '未关联' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.id)">
              {{ row.useFlag === 0 ? '详情/审核' : '详情' }}
            </el-button>
            <el-button
              v-if="canUpload && row.useFlag === 0"
              link
              type="danger"
              size="small"
              @click="handleDeleteRow(row)"
            >
              删除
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
          @current-change="loadList"
        />
      </div>
    </section>

    <!-- 发票详情 / 校对 / 核验 -->
    <el-dialog v-model="detailVisible" title="发票详情" width="860px" destroy-on-close>
      <div v-if="detailLoading" class="dialog-body">
        <el-skeleton :rows="7" animated />
      </div>
      <div v-else-if="detail" class="dialog-body">
        <div class="detail-tags">
          <el-tag :type="ocrStatusType(detail.ocrStatus)" size="small" effect="light">
            识别：{{ dictStore.label('OcrStatus', detail.ocrStatus) }}
          </el-tag>
          <el-tag :type="verifyStatusType(detail.verifyStatus)" size="small" effect="light">
            核验：{{ dictStore.label('VerifyStatus', detail.verifyStatus) }}
          </el-tag>
          <el-tag :type="useFlagType(detail.useFlag)" size="small" effect="plain">
            {{ dictStore.label('UseFlag', detail.useFlag) }}
          </el-tag>
          <el-tag v-if="detail.claimId > 0" type="info" size="small" effect="plain">
            关联：{{ detail.claimNo || `#${detail.claimId}` }}
          </el-tag>
          <span v-if="detail.ocrConfidence != null" class="text-small text-muted">
            识别置信度 {{ formatNumber(detail.ocrConfidence) }}%
          </span>
          <span v-if="detail.verifyRemark" class="text-small text-muted">
            {{ detail.verifyRemark }}
          </span>
        </div>

        <el-alert
          v-if="!editable"
          type="info"
          :closable="false"
          show-icon
          title="发票已被报销单使用，票面信息与核验结论已锁定"
          class="mb-16"
        />

        <el-form :model="editForm" label-width="120px" :disabled="!editable" size="default">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="发票号码">
                <el-input v-model.trim="editForm.invoiceNo" maxlength="32" placeholder="未识别时请人工补录" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="发票代码">
                <el-input v-model.trim="editForm.invoiceCode" maxlength="32" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="发票类型">
                <el-select v-model="editForm.invoiceType" style="width: 100%">
                  <el-option
                    v-for="item in dictStore.options('InvoiceType')"
                    :key="item.code"
                    :label="item.label"
                    :value="item.code"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开票日期">
                <el-date-picker
                  v-model="editForm.invoiceDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="购买方名称">
                <el-input v-model.trim="editForm.buyerName" maxlength="128" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="购买方税号">
                <el-input v-model.trim="editForm.buyerTaxNo" maxlength="32" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="销售方名称">
                <el-input v-model.trim="editForm.sellerName" maxlength="128" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="销售方税号">
                <el-input v-model.trim="editForm.sellerTaxNo" maxlength="32" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="价税合计">
                <el-input-number
                  v-model="editForm.totalAmount"
                  :min="0"
                  :precision="2"
                  :controls="false"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="税额">
                <el-input-number
                  v-model="editForm.taxAmount"
                  :min="0"
                  :precision="2"
                  :controls="false"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="不含税金额">
                <el-input-number
                  v-model="editForm.withoutTaxAmount"
                  :min="0"
                  :precision="2"
                  :controls="false"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="校验码">
                <el-input v-model.trim="editForm.checkCode" maxlength="32" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="备注">
                <el-input v-model.trim="editForm.remark" maxlength="255" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>

        <div v-if="detail.items && detail.items.length" class="mt-16">
          <span class="panel-title">货物 / 服务明细</span>
          <el-table
            :data="detail.items"
            border
            size="small"
            class="mt-16"
            :header-cell-style="{ background: '#f8fafd', color: '#5b667a', fontWeight: '600' }"
          >
            <el-table-column label="#" type="index" width="46" align="center" />
            <el-table-column prop="goodsName" label="名称" min-width="180" show-overflow-tooltip />
            <el-table-column prop="unit" label="单位" width="70" align="center" />
            <el-table-column label="数量" width="90" align="right">
              <template #default="{ row }">{{ formatNumber(row.quantity) }}</template>
            </el-table-column>
            <el-table-column label="单价" width="100" align="right">
              <template #default="{ row }">{{ formatNumber(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="110" align="right">
              <template #default="{ row }">{{ formatNumber(row.amount) }}</template>
            </el-table-column>
            <el-table-column label="税率" width="80" align="center">
              <template #default="{ row }">{{ formatNumber(row.taxRate) }}%</template>
            </el-table-column>
            <el-table-column label="税额" width="100" align="right">
              <template #default="{ row }">{{ formatNumber(row.taxAmount) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </div>

      <template #footer>
        <div class="dialog-footer">
          <el-button
            v-if="detail && editable && canUpload"
            type="danger"
            plain
            :icon="Delete"
            @click="handleDeleteDetail"
          >
            删除发票
          </el-button>
          <div class="footer-right">
            <el-button @click="detailVisible = false">关闭</el-button>
            <el-button
              v-if="detail && editable && canModify"
              type="danger"
              plain
              :loading="verifying === 2"
              @click="handleVerify(2)"
            >
              核验不通过
            </el-button>
            <el-button
              v-if="detail && editable && canModify"
              type="success"
              plain
              :loading="verifying === 1"
              @click="handleVerify(1)"
            >
              核验通过
            </el-button>
            <el-button
              v-if="detail && editable && canModify"
              type="primary"
              :loading="saving"
              @click="handleSave"
            >
              保存修改
            </el-button>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, RefreshLeft, Search, Upload } from '@element-plus/icons-vue'

import {
  checkDuplicate,
  deleteInvoice,
  getInvoice,
  pageInvoices,
  updateInvoice,
  uploadInvoice,
  verifyInvoice
} from '@/api/invoice'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { formatAmount, formatDate, formatNumber } from '@/utils/format'
import { ocrStatusType, verifyStatusType } from '@/utils/status'

const dictStore = useDictStore()
const userStore = useUserStore()

const loading = ref(false)
const uploading = ref(false)
const rows = ref([])
const total = ref(0)
const fileInputRef = ref(null)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  invoiceNo: '',
  invoiceType: null,
  useFlag: null,
  ocrStatus: null
})

const canUpload = computed(() => userStore.hasPermission('invoice:upload'))
const canModify = computed(
  () => userStore.hasPermission('invoice:upload') || userStore.hasPermission('claim:audit')
)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const saving = ref(false)
const verifying = ref(0)
const editForm = reactive({
  invoiceNo: '',
  invoiceCode: '',
  invoiceType: 7,
  invoiceDate: '',
  buyerName: '',
  buyerTaxNo: '',
  sellerName: '',
  sellerTaxNo: '',
  totalAmount: 0,
  taxAmount: 0,
  withoutTaxAmount: 0,
  checkCode: '',
  remark: ''
})

/** 未使用且未关联报销单时才允许校对与核验 */
const editable = computed(
  () => Boolean(detail.value) && detail.value.useFlag === 0 && !(detail.value.claimId > 0)
)

const useFlagType = (code) => {
  if (code === 1) return 'success'
  if (code === 2) return 'danger'
  return 'info'
}

function buildParams() {
  const params = { ...query }
  Object.keys(params).forEach((key) => {
    if (params[key] === null || params[key] === undefined || params[key] === '') {
      delete params[key]
    }
  })
  return params
}

async function loadList() {
  loading.value = true
  try {
    const page = await pageInvoices(buildParams())
    rows.value = page?.records ?? []
    total.value = Number(page?.total ?? 0)
  } catch (error) {
    rows.value = []
    total.value = 0
    showError(error, '发票池加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  query.invoiceNo = ''
  query.invoiceType = null
  query.useFlag = null
  query.ocrStatus = null
  handleSearch()
}

function pickFile() {
  fileInputRef.value?.click()
}

async function handleFileChange(event) {
  const file = event.target?.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('发票文件不能超过 10MB')
    return
  }
  uploading.value = true
  try {
    const result = await uploadInvoice(file)
    if (result?.status === 2) {
      ElMessage.success(`发票识别成功：${result.invoiceNo || ''}`)
    } else {
      ElMessage.warning(result?.message || '发票识别失败，请人工补录票面信息')
    }
    await loadList()
    if (result?.invoiceId) openDetail(result.invoiceId)
  } catch (error) {
    showError(error, '发票上传失败')
  } finally {
    uploading.value = false
  }
}

async function loadDetail(id) {
  detailLoading.value = true
  try {
    const data = await getInvoice(id)
    detail.value = data
    Object.assign(editForm, {
      invoiceNo: data.invoiceNo || '',
      invoiceCode: data.invoiceCode || '',
      invoiceType: data.invoiceType || 7,
      invoiceDate: data.invoiceDate || '',
      buyerName: data.buyerName || '',
      buyerTaxNo: data.buyerTaxNo || '',
      sellerName: data.sellerName || '',
      sellerTaxNo: data.sellerTaxNo || '',
      totalAmount: Number(data.totalAmount) || 0,
      taxAmount: Number(data.taxAmount) || 0,
      withoutTaxAmount: Number(data.withoutTaxAmount) || 0,
      checkCode: data.checkCode || '',
      remark: data.remark || ''
    })
  } catch (error) {
    showError(error, '发票详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

function openDetail(id) {
  detailVisible.value = true
  detail.value = null
  loadDetail(id)
}

async function handleSave() {
  if (saving.value || !detail.value) return
  if (!editForm.invoiceNo) {
    ElMessage.warning('请填写发票号码')
    return
  }
  saving.value = true
  try {
    await updateInvoice(detail.value.id, {
      ...editForm,
      invoiceDate: editForm.invoiceDate || null
    })
    ElMessage.success('发票信息已保存')
    await loadDetail(detail.value.id)
    loadList()
  } catch (error) {
    showError(error, '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleVerify(status) {
  if (verifying.value || !detail.value) return
  let remark = ''
  if (status === 2) {
    try {
      const result = await ElMessageBox.prompt('请填写核验不通过原因', '核验不通过', {
        confirmButtonText: '确认',
        cancelButtonText: '取消',
        inputPlaceholder: '如：票面信息模糊 / 发票号码有误',
        inputValidator: () => true
      })
      remark = result.value || ''
    } catch {
      return
    }
  } else {
    try {
      await ElMessageBox.confirm('确认该发票票面信息核验通过？', '核验通过', {
        type: 'success',
        confirmButtonText: '确认通过',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }
  }
  verifying.value = status
  try {
    await verifyInvoice(detail.value.id, { verifyStatus: status, remark })
    ElMessage.success(status === 1 ? '已标记为核验通过' : '已标记为核验不通过')
    await loadDetail(detail.value.id)
    loadList()
  } catch (error) {
    showError(error, '核验操作失败')
  } finally {
    verifying.value = 0
  }
}

async function handleDeleteDetail() {
  if (!detail.value) return
  try {
    await ElMessageBox.confirm(`确认删除发票「${detail.value.invoiceNo || '#' + detail.value.id}」？`, '删除发票', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteInvoice(detail.value.id)
    ElMessage.success('发票已删除')
    detailVisible.value = false
    loadList()
  } catch (error) {
    showError(error, '删除失败')
  }
}

async function handleDeleteRow(row) {
  try {
    await ElMessageBox.confirm(`确认删除发票「${row.invoiceNo || '未识别'}」？`, '删除发票', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteInvoice(row.id)
    ElMessage.success('发票已删除')
    loadList()
  } catch (error) {
    showError(error, '删除失败')
  }
}

async function handleDuplicateCheck() {
  let invoiceNo = ''
  try {
    const result = await ElMessageBox.prompt('输入发票号码，校验是否已被其他报销单使用', '发票查重', {
      confirmButtonText: '查重',
      cancelButtonText: '取消',
      inputPlaceholder: '请输入发票号码',
      inputValidator: (value) => (value && value.trim() ? true : '请输入发票号码')
    })
    invoiceNo = result.value.trim()
  } catch {
    return
  }
  try {
    const result = await checkDuplicate(invoiceNo)
    await ElMessageBox.alert(result.message || '查重完成', result.duplicated ? '发现重复报销' : '查重结果', {
      type: result.duplicated ? 'warning' : 'success',
      confirmButtonText: '知道了'
    }).catch(() => {})
  } catch (error) {
    showError(error, '查重失败')
  }
}

onMounted(() => {
  loadList()
})
</script>

<style scoped>
.invoice-pool {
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

.toolbar {
  flex-wrap: wrap;
}

.toolbar-actions {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

.detail-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
}

.dialog-body {
  min-height: 120px;
}

.dialog-footer {
  display: flex;
  align-items: center;
  gap: 8px;
}

.footer-right {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

.invoice-pool :deep(.el-table__cell) {
  font-size: 13px;
}
</style>
