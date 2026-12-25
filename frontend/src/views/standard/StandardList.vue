<template>
  <div class="standard-list">
    <header v-if="!embedded" class="page-head">
      <div>
        <h1>费用标准</h1>
        <p>按「报销类型 + 费用类型 + 职级 + 城市级别」四元组维护限额标准，支持上浮比例与生效期</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建标准</el-button>
    </header>
    <div v-else class="embedded-head">
      <span class="text-small text-muted">
        按「报销类型 + 费用类型 + 职级 + 城市级别」四元组维护限额标准，供「费用标准」类规则（如 R005）匹配使用
      </span>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建标准</el-button>
    </div>

    <!-- 标准匹配测试 -->
    <section class="panel">
      <div class="panel-body">
        <div class="match-head">
          <span class="panel-title">标准匹配</span>
          <span class="text-small text-muted">按当前生效日期与启用状态匹配，精确匹配优先于「不限」</span>
        </div>
        <div class="match-form">
          <el-select v-model="matchForm.claimType" placeholder="报销类型" style="width: 150px">
            <el-option
              v-for="item in dictStore.options('ClaimType')"
              :key="item.code"
              :label="item.label"
              :value="item.code"
            />
          </el-select>
          <el-select v-model="matchForm.expenseType" placeholder="费用类型" style="width: 150px">
            <el-option
              v-for="item in dictStore.options('ExpenseType')"
              :key="item.code"
              :label="item.label"
              :value="item.code"
            />
          </el-select>
          <el-select v-model="matchForm.cityLevel" placeholder="城市级别" style="width: 140px">
            <el-option
              v-for="item in dictStore.options('CityLevel')"
              :key="item.code"
              :label="item.label"
              :value="item.code"
            />
          </el-select>
          <el-input
            v-model.trim="matchForm.jobLevel"
            placeholder="职级（选填，如 P5）"
            clearable
            style="width: 170px"
          />
          <el-button type="primary" :icon="Search" :loading="matching" @click="handleMatch">匹配标准</el-button>
        </div>

        <el-descriptions
          v-if="matchDone && matchResult"
          :column="4"
          border
          size="small"
          class="match-result"
        >
          <el-descriptions-item label="标准编码">{{ matchResult.standardCode }}</el-descriptions-item>
          <el-descriptions-item label="标准名称">{{ matchResult.standardName }}</el-descriptions-item>
          <el-descriptions-item label="限额标准">{{ limitText(matchResult) }}</el-descriptions-item>
          <el-descriptions-item label="允许上浮">{{ matchResult.exceedRatio ?? 0 }}%</el-descriptions-item>
          <el-descriptions-item label="有效期">
            {{ matchResult.effectiveDate || '-' }} ~ {{ matchResult.expireDate || '长期' }}
          </el-descriptions-item>
          <el-descriptions-item label="备注" :span="3">{{ matchResult.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-else-if="matchDone"
          title="未匹配到当前生效的费用标准"
          type="info"
          :closable="false"
          show-icon
          class="match-result"
        />
      </div>
    </section>

    <section class="panel">
      <div class="toolbar">
        <el-input
          v-model.trim="query.keyword"
          placeholder="标准编码 / 名称"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
        <el-select v-model="query.claimType" placeholder="报销类型" clearable style="width: 140px">
          <el-option
            v-for="item in dictStore.options('ClaimType')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <el-select v-model="query.expenseType" placeholder="费用类型" clearable style="width: 140px">
          <el-option
            v-for="item in dictStore.options('ExpenseType')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <el-select v-model="query.cityLevel" placeholder="城市级别" clearable style="width: 130px">
          <el-option
            v-for="item in dictStore.options('CityLevel')"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 110px">
          <el-option
            v-for="item in dictStore.options('EnableStatus')"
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
        empty-text="暂无费用标准"
      >
        <el-table-column prop="standardCode" label="标准编码" width="150">
          <template #default="{ row }">
            <span class="mono">{{ row.standardCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="standardName" label="标准名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="适用报销类型" width="120" align="center">
          <template #default="{ row }">{{ claimTypeText(row.claimType) }}</template>
        </el-table-column>
        <el-table-column label="费用类型" width="120" align="center">
          <template #default="{ row }">{{ expenseTypeText(row.expenseType) }}</template>
        </el-table-column>
        <el-table-column label="职级" width="80" align="center">
          <template #default="{ row }">
            {{ !row.jobLevel || row.jobLevel === '0' ? '不限' : row.jobLevel }}
          </template>
        </el-table-column>
        <el-table-column label="城市级别" width="100" align="center">
          <template #default="{ row }">{{ dictStore.label('CityLevel', row.cityLevel) }}</template>
        </el-table-column>
        <el-table-column label="限额标准" width="150" align="center">
          <template #default="{ row }">{{ limitText(row) }}</template>
        </el-table-column>
        <el-table-column label="上浮比例" width="90" align="center">
          <template #default="{ row }">{{ Number(row.exceedRatio || 0) }}%</template>
        </el-table-column>
        <el-table-column label="有效期" width="200" align="center">
          <template #default="{ row }">
            {{ row.effectiveDate || '-' }} ~ {{ row.expireDate || '长期' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 0"
              inline-prompt
              active-text="启用"
              inactive-text="停用"
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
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
          @current-change="loadStandards"
        />
      </div>
    </section>

    <!-- 新建 / 编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑费用标准' : '新建费用标准'"
      width="680px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="标准编码" prop="standardCode">
              <el-input v-model.trim="form.standardCode" placeholder="如 STD-HOTEL-04" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标准名称" prop="standardName">
              <el-input v-model.trim="form.standardName" placeholder="如 住宿费标准-一线城市" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报销类型" prop="claimType">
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
          <el-col :span="12">
            <el-form-item label="费用类型" prop="expenseType">
              <el-select v-model="form.expenseType" style="width: 100%">
                <el-option label="全部" :value="0" />
                <el-option
                  v-for="item in dictStore.options('ExpenseType')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="适用职级" prop="jobLevel">
              <el-input v-model.trim="form.jobLevel" placeholder="0 表示不限，如 P5" maxlength="16" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="城市级别" prop="cityLevel">
              <el-select v-model="form.cityLevel" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('CityLevel')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="限额单位" prop="limitUnit">
              <el-select v-model="form.limitUnit" style="width: 100%">
                <el-option
                  v-for="item in dictStore.options('LimitUnit')"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="限额值" prop="limitAmount">
              <el-input-number
                v-model="form.limitAmount"
                :min="0"
                :step="10"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上浮比例(%)" prop="exceedRatio">
              <el-input-number
                v-model="form.exceedRatio"
                :min="0"
                :max="100"
                :step="1"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生效日期" prop="effectiveDate">
              <el-date-picker
                v-model="form.effectiveDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择生效日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="失效日期" prop="expireDate">
              <el-date-picker
                v-model="form.expireDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="空表示长期有效"
                clearable
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio :value="0">启用</el-radio>
                <el-radio :value="1">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input
                v-model="form.remark"
                type="textarea"
                :rows="2"
                maxlength="255"
                show-word-limit
                placeholder="选填"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ isEdit ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshLeft, Search } from '@element-plus/icons-vue'

import {
  createStandard,
  deleteStandard,
  getStandard,
  matchStandard,
  pageStandards,
  updateStandard
} from '@/api/base'
import { showError } from '@/api/request'
import { useDictStore } from '@/stores/dict'

defineProps({
  embedded: { type: Boolean, default: false }
})

const dictStore = useDictStore()

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  claimType: null,
  expenseType: null,
  cityLevel: null,
  status: null
})

function claimTypeText(code) {
  return code === 0 || code === null || code === undefined
    ? '全部'
    : dictStore.label('ClaimType', code)
}

function expenseTypeText(code) {
  return code === 0 || code === null || code === undefined
    ? '全部'
    : dictStore.label('ExpenseType', code)
}

function limitText(row) {
  if (row.limitUnit === 4) return '按实报销'
  return `${Number(row.limitAmount || 0).toFixed(2)} ${dictStore.label('LimitUnit', row.limitUnit)}`
}

async function loadStandards() {
  loading.value = true
  try {
    const data = await pageStandards({ ...query })
    rows.value = data?.records || []
    total.value = data?.total || 0
  } catch (error) {
    rows.value = []
    total.value = 0
    showError(error, '费用标准加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadStandards()
}

function handleReset() {
  query.keyword = ''
  query.claimType = null
  query.expenseType = null
  query.cityLevel = null
  query.status = null
  handleSearch()
}

/* ----------------------------- 标准匹配 ----------------------------- */

const matchForm = reactive({
  claimType: 1,
  expenseType: 1,
  cityLevel: 1,
  jobLevel: ''
})
const matching = ref(false)
const matchDone = ref(false)
const matchResult = ref(null)

async function handleMatch() {
  if (matchForm.claimType === null || matchForm.expenseType === null || matchForm.cityLevel === null) {
    ElMessage.warning('请选择报销类型、费用类型与城市级别')
    return
  }
  matching.value = true
  try {
    const params = {
      claimType: matchForm.claimType,
      expenseType: matchForm.expenseType,
      cityLevel: matchForm.cityLevel
    }
    if (matchForm.jobLevel) params.jobLevel = matchForm.jobLevel
    matchResult.value = await matchStandard(params)
    matchDone.value = true
  } catch (error) {
    showError(error, '匹配失败')
  } finally {
    matching.value = false
  }
}

/* ----------------------------- 新建 / 编辑 ----------------------------- */

const dialogVisible = ref(false)
const isEdit = ref(false)
const editingId = ref(null)
const formRef = ref(null)

const emptyForm = () => ({
  standardCode: '',
  standardName: '',
  claimType: 0,
  expenseType: 0,
  jobLevel: '0',
  cityLevel: 0,
  limitAmount: 0,
  limitUnit: 1,
  exceedRatio: 0,
  effectiveDate: new Date().toISOString().slice(0, 10),
  expireDate: null,
  status: 0,
  remark: ''
})

const form = reactive(emptyForm())

const rules = {
  standardCode: [
    { required: true, message: '请输入标准编码', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: '标准编码需为 2 ~ 32 位字母、数字、下划线或短横线',
      trigger: 'blur'
    }
  ],
  standardName: [
    { required: true, message: '请输入标准名称', trigger: 'blur' },
    { max: 64, message: '标准名称不能超过 64 个字符', trigger: 'blur' }
  ],
  claimType: [{ required: true, message: '请选择报销类型', trigger: 'change' }],
  expenseType: [{ required: true, message: '请选择费用类型', trigger: 'change' }],
  cityLevel: [{ required: true, message: '请选择城市级别', trigger: 'change' }],
  limitUnit: [{ required: true, message: '请选择限额单位', trigger: 'change' }],
  limitAmount: [{ required: true, message: '请输入限额值', trigger: 'blur' }],
  effectiveDate: [{ required: true, message: '请选择生效日期', trigger: 'change' }]
}

function resetForm() {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function openCreate() {
  isEdit.value = false
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

async function openEdit(row) {
  try {
    const data = await getStandard(row.id)
    isEdit.value = true
    editingId.value = row.id
    resetForm()
    Object.assign(form, {
      standardCode: data.standardCode || '',
      standardName: data.standardName || '',
      claimType: data.claimType ?? 0,
      expenseType: data.expenseType ?? 0,
      jobLevel: data.jobLevel || '0',
      cityLevel: data.cityLevel ?? 0,
      limitAmount: Number(data.limitAmount || 0),
      limitUnit: data.limitUnit ?? 1,
      exceedRatio: Number(data.exceedRatio || 0),
      effectiveDate: data.effectiveDate || null,
      expireDate: data.expireDate || null,
      status: data.status ?? 0,
      remark: data.remark || ''
    })
    dialogVisible.value = true
  } catch (error) {
    showError(error, '费用标准加载失败')
  }
}

function buildPayload(source) {
  return {
    standardCode: source.standardCode,
    standardName: source.standardName,
    claimType: source.claimType ?? 0,
    expenseType: source.expenseType ?? 0,
    jobLevel: source.jobLevel || '0',
    cityLevel: source.cityLevel ?? 0,
    limitAmount: Number(source.limitAmount || 0),
    limitUnit: source.limitUnit ?? 1,
    exceedRatio: Number(source.exceedRatio || 0),
    effectiveDate: source.effectiveDate || null,
    expireDate: source.expireDate || null,
    status: source.status ?? 0,
    remark: source.remark || ''
  }
}

async function submitForm() {
  if (saving.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (form.expireDate && form.effectiveDate && form.expireDate < form.effectiveDate) {
    ElMessage.warning('失效日期不能早于生效日期')
    return
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateStandard(editingId.value, buildPayload(form))
      ElMessage.success('费用标准已更新')
    } else {
      await createStandard(buildPayload(form))
      ElMessage.success('费用标准已创建')
    }
    dialogVisible.value = false
    await loadStandards()
  } catch (error) {
    showError(error, isEdit.value ? '保存失败' : '创建失败')
  } finally {
    saving.value = false
  }
}

async function handleStatusChange(row, enabled) {
  const status = enabled ? 0 : 1
  try {
    await updateStandard(row.id, { ...buildPayload(row), status })
    ElMessage.success(status === 0 ? '已启用' : '已停用')
    await loadStandards()
  } catch (error) {
    showError(error, '状态修改失败')
    await loadStandards()
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `删除后「${row.standardName || row.standardCode}」将不再参与费用标准匹配，确认删除？`,
      '删除费用标准',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteStandard(row.id)
    ElMessage.success('已删除')
    await loadStandards()
  } catch (error) {
    showError(error, '删除失败')
  }
}

onMounted(loadStandards)

defineExpose({ refresh: loadStandards })
</script>

<style scoped>
.standard-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.embedded-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.match-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 14px;
}

.match-form {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.match-result {
  margin-top: 16px;
}
</style>
