<template>
  <div class="dashboard">
    <!-- 欢迎条 -->
    <section class="welcome">
      <div class="welcome-main">
        <p class="welcome-date">{{ today }}</p>
        <h1>{{ greeting }}，{{ userStore.displayName }}</h1>
        <p class="welcome-desc">
          这里可以提交报销单、跟踪审批进度。报销单提交后将自动执行规则机审，
          命中拦截规则的单据需先处理问题项才能进入审批。
        </p>
        <div class="welcome-actions">
          <el-button type="primary" :icon="Plus" @click="router.push('/claim/create')">
            新建报销单
          </el-button>
          <el-button :icon="Document" @click="router.push('/claim')">我的报销</el-button>
        </div>
      </div>

      <div class="welcome-side">
        <div class="side-item">
          <span class="side-label">登录账号</span>
          <span class="side-value">{{ userStore.username || '-' }}</span>
        </div>
        <div class="side-item">
          <span class="side-label">用户 ID</span>
          <span class="side-value">{{ userStore.userId ?? '-' }}</span>
        </div>
        <div class="side-item">
          <span class="side-label">字典同步</span>
          <span class="side-value">
            <el-tag :type="dictState.type" size="small" effect="light">{{ dictState.text }}</el-tag>
          </span>
        </div>
      </div>
    </section>

    <!-- 快捷入口 -->
    <section class="entry-grid">
      <article
        v-for="entry in entries"
        :key="entry.path"
        class="entry-card"
        @click="router.push(entry.path)"
      >
        <div class="entry-icon" :style="{ background: entry.bg, color: entry.color }">
          <el-icon :size="20"><component :is="entry.icon" /></el-icon>
        </div>
        <div class="entry-text">
          <strong>{{ entry.title }}</strong>
          <span>{{ entry.desc }}</span>
        </div>
        <el-icon class="entry-arrow"><ArrowRight /></el-icon>
      </article>
    </section>

    <div class="dashboard-columns">
      <!-- 状态机说明：数据直接来自后端 ClaimStatus 字典 -->
      <section class="panel column-main">
        <div class="panel-body">
          <div class="flex-between mb-16">
            <span class="panel-title">报销单状态流转</span>
            <span class="text-small text-muted">来源：字典 ClaimStatus</span>
          </div>

          <el-steps :active="1" align-center finish-status="success" class="status-steps">
            <el-step
              v-for="step in flowSteps"
              :key="step.code"
              :title="step.label"
              :description="step.hint"
            />
          </el-steps>

          <el-divider />

          <div class="dict-block">
            <div class="dict-item">
              <span class="text-small text-muted">报销类型 ClaimType</span>
              <div class="tag-row">
                <el-tag
                  v-for="item in dictStore.options('ClaimType')"
                  :key="item.code"
                  size="small"
                  effect="plain"
                >
                  {{ item.label }}
                </el-tag>
              </div>
            </div>

            <div class="dict-item">
              <span class="text-small text-muted">机审结论 AuditResult</span>
              <div class="tag-row">
                <el-tag
                  v-for="item in dictStore.options('AuditResult')"
                  :key="item.code"
                  size="small"
                  :type="auditTagType(item.code)"
                  effect="light"
                >
                  {{ item.label }}
                </el-tag>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 后端接入情况 -->
      <section class="panel column-side">
        <div class="panel-body">
          <div class="flex-between mb-16">
            <span class="panel-title">后端接口接入情况</span>
          </div>

          <ul class="api-list">
            <li v-for="api in apiStatus" :key="api.name">
              <el-icon :size="15" :class="api.ready ? 'ok' : 'pending'">
                <CircleCheckFilled v-if="api.ready" />
                <Clock v-else />
              </el-icon>
              <div class="api-text">
                <strong>{{ api.name }}</strong>
                <code>{{ api.path }}</code>
              </div>
              <el-tag :type="api.ready ? 'success' : 'info'" size="small" effect="plain">
                {{ api.ready ? '已对接' : '待实现' }}
              </el-tag>
            </li>
          </ul>

          <el-alert
            title="待实现的模块页面已建好路由与交互骨架，接口就绪后即可联调，无需调整工程结构。"
            type="info"
            :closable="false"
            show-icon
            class="mt-16"
          />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowRight,
  Coin,
  Document,
  Folder,
  Plus,
  SetUp,
  Stamp,
  Tickets
} from '@element-plus/icons-vue'

import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()
const dictStore = useDictStore()

const today = new Date().toLocaleDateString('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long'
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const entries = [
  {
    path: '/claim/create',
    title: '新建报销单',
    desc: '填写费用明细并上传发票',
    icon: Plus,
    bg: '#eaf0ff',
    color: '#2f6bff'
  },
  {
    path: '/claim',
    title: '我的报销',
    desc: '查询单据状态与审批进度',
    icon: Document,
    bg: '#e8f7ef',
    color: '#16a34a'
  },
  {
    path: '/approval/todo',
    title: '待我审批',
    desc: '处理待办审批任务',
    icon: Stamp,
    bg: '#fff3e6',
    color: '#d97706'
  },
  {
    path: '/invoice',
    title: '发票池',
    desc: '发票识别结果与查重',
    icon: Tickets,
    bg: '#f0ecff',
    color: '#6d4aff'
  }
]

/** 主流程节点：草稿 → 机审 → 审批 → 支付 */
const flowSteps = computed(() => {
  const options = dictStore.options('ClaimStatus')
  const pick = (code, hint) => {
    const item = options.find((opt) => opt.code === code)
    return { code, label: item?.label || `状态${code}`, hint }
  }

  return [
    pick(0, '暂存待提交'),
    pick(1, '规则引擎自动校验'),
    pick(3, '进入审批链路'),
    pick(5, '审批全部通过'),
    pick(7, '财务完成付款')
  ]
})

const apiStatus = [
  { name: '用户认证与人员管理', path: '/user/login · /user/**', ready: true },
  { name: '数据字典', path: '/dict/all', ready: true },
  { name: '权限与角色', path: '/role/** · /permission/**', ready: true },
  { name: '报销单', path: '/claim/**', ready: false },
  { name: '审批中心', path: '/approval/**', ready: false },
  { name: '发票与 OCR', path: '/invoice/**', ready: false },
  { name: '公司 / 标准 / 规则', path: '/company · /standard · /rule', ready: false }
]

const auditTagType = (code) => {
  if (code === 1) return 'success'
  if (code === 2) return 'warning'
  if (code === 3) return 'danger'
  return 'info'
}

/** 字典同步状态标签：ready/loading/error 三态，避免把失败显示成可用 */
const dictState = computed(() => {
  if (dictStore.status === 'ready') return { type: 'success', text: `已同步 ${dictStore.count} 项` }
  if (dictStore.status === 'error') return { type: 'danger', text: '同步失败' }
  return { type: 'warning', text: '同步中' }
})

onMounted(() => {
  // 守卫通常已拉取；此处仅兜底，未就绪时才真正发请求
  dictStore.ensure()
})
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* ---------------- 欢迎条 ---------------- */

.welcome {
  display: flex;
  gap: 24px;
  justify-content: space-between;
  padding: 26px 28px;
  border-radius: var(--app-radius-lg);
  background: linear-gradient(120deg, #ffffff 0%, #f3f7ff 60%, #eaf0ff 100%);
  border: 1px solid #dfe8ff;
}

.welcome-main {
  max-width: 620px;
}

.welcome-date {
  margin: 0 0 6px;
  font-size: 12.5px;
  color: var(--app-text-muted);
}

.welcome h1 {
  margin: 0 0 10px;
  font-size: 23px;
  font-weight: 600;
  color: var(--app-text);
}

.welcome-desc {
  margin: 0 0 18px;
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--app-text-secondary);
}

.welcome-actions {
  display: flex;
  gap: 10px;
}

.welcome-side {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 200px;
  padding-left: 24px;
  border-left: 1px dashed #cfdcf7;
}

.side-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.side-label {
  font-size: 12.5px;
  color: var(--app-text-muted);
}

.side-value {
  font-size: 13px;
  font-weight: 500;
  color: var(--app-text);
}

/* ---------------- 快捷入口 ---------------- */

.entry-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.entry-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 18px;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius);
  cursor: pointer;
  transition: border-color 0.18s, box-shadow 0.18s, transform 0.18s;
}

.entry-card:hover {
  border-color: #c7d7ff;
  box-shadow: var(--app-shadow);
  transform: translateY(-1px);
}

.entry-icon {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  flex: 0 0 38px;
  border-radius: 10px;
}

.entry-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.entry-text strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text);
}

.entry-text span {
  font-size: 12px;
  color: var(--app-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.entry-arrow {
  margin-left: auto;
  color: #c3ccdb;
}

/* ---------------- 双栏 ---------------- */

.dashboard-columns {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 16px;
}

.dashboard-columns .panel + .panel {
  margin-top: 0;
}

.status-steps {
  padding: 8px 0 4px;
}

.status-steps :deep(.el-step__title) {
  font-size: 13px;
}

.status-steps :deep(.el-step__description) {
  font-size: 11.5px;
}

.dict-block {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.dict-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

/* ---------------- 接口清单 ---------------- */

.api-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.api-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px dashed var(--app-border);
}

.api-list li:last-child {
  padding-bottom: 0;
  border-bottom: none;
}

.api-list .ok {
  color: var(--app-success);
}

.api-list .pending {
  color: var(--app-text-muted);
}

.api-text {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.api-text strong {
  font-size: 13px;
  font-weight: 500;
  color: var(--app-text);
}

.api-text code {
  font-size: 11.5px;
  color: var(--app-text-muted);
  font-family: 'JetBrains Mono', Consolas, monospace;
}

@media (max-width: 1280px) {
  .entry-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .dashboard-columns {
    grid-template-columns: minmax(0, 1fr);
  }

  .welcome-side {
    display: none;
  }
}
</style>
