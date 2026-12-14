<template>
  <div class="placeholder">
    <header class="page-head">
      <div>
        <h1>{{ meta.title }}</h1>
        <p>{{ meta.desc }}</p>
      </div>
      <el-tag type="info" effect="plain">模块待接入</el-tag>
    </header>

    <section class="panel">
      <div class="panel-body">
        <div class="status-block">
          <el-icon :size="34" color="#c3ccdb"><Tools /></el-icon>
          <div>
            <h2>该模块的前端骨架已就绪，后端接口尚未提供</h2>
            <p>
              路由 <code>{{ route.path }}</code> 已注册并纳入鉴权与菜单体系。
              下方列出本模块的后端契约与数据表，接口实现后替换本页面为业务组件即可，
              路由、菜单与权限判断均无需改动。
            </p>
          </div>
        </div>

        <el-divider />

        <div class="plan-grid">
          <div class="plan-col">
            <span class="plan-label">规划接口</span>
            <ul class="plan-list">
              <li v-for="api in plan.apis" :key="api">
                <code>{{ api }}</code>
              </li>
            </ul>
          </div>

          <div class="plan-col">
            <span class="plan-label">关联数据表</span>
            <ul class="plan-list">
              <li v-for="table in meta.tables || []" :key="table">
                <code>{{ table }}</code>
              </li>
            </ul>
          </div>

          <div class="plan-col">
            <span class="plan-label">页面能力</span>
            <ul class="plan-list">
              <li v-for="feature in plan.features" :key="feature">{{ feature }}</li>
            </ul>
          </div>
        </div>

        <div class="actions">
          <el-button type="primary" plain :icon="Document" @click="router.push('/claim')">
            返回我的报销
          </el-button>
          <el-button :icon="Odometer" @click="router.push('/dashboard')">回到工作台</el-button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Document, Odometer, Tools } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()

const meta = computed(() => route.meta || {})

/** 各待接入模块的规划说明，按路由 meta.module 取用 */
const PLANS = {
  invoice: {
    apis: [
      'GET /invoice/page',
      'POST /invoice/ocr（multipart 上传 + 识别）',
      'GET /invoice/ocr/{id}',
      'GET /invoice/duplicate-check'
    ],
    features: ['发票上传与 OCR 识别进度', '票面字段校对与人工修正', '按发票号码查重', '被报销单引用状态追踪']
  },
  project: {
    apis: ['GET /project/page', 'GET /project/options', 'POST /project'],
    features: ['项目列表与预算执行率', '报销金额按项目归集', '预算余额校验', '项目结项与暂停']
  },
  standard: {
    apis: ['GET /standard/page', 'GET /standard/match'],
    features: ['限额标准维护（四元组匹配）', '允许上浮比例配置', '生效/失效日期区间', '填单时实时限额提示']
  },
  rule: {
    apis: [
      'GET /rule/page',
      'GET /rule/{id}',
      'PUT /rule/{id}/status',
      'GET /rule/log/page'
    ],
    features: ['规则条件表达式配置', '风险分值与拦截阈值', '规则启停', '机审执行日志追溯']
  }
}

const plan = computed(() => PLANS[meta.value.module] || { apis: [], features: [] })
</script>

<style scoped>
.placeholder {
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
  max-width: 720px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--app-text-muted);
}

.status-block {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.status-block h2 {
  margin: 0 0 8px;
  font-size: 16px;
  font-weight: 600;
}

.status-block p {
  margin: 0;
  font-size: 13px;
  line-height: 1.8;
  color: var(--app-text-secondary);
}

.status-block code,
.plan-list code {
  padding: 1px 6px;
  border-radius: 4px;
  background: #f1f4fb;
  color: #3b4a63;
  font-family: 'JetBrains Mono', Consolas, monospace;
  font-size: 12px;
}

.plan-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 24px;
}

.plan-label {
  display: inline-block;
  margin-bottom: 10px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--app-text-muted);
  letter-spacing: 0.4px;
}

.plan-list {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  line-height: 2;
  color: var(--app-text-secondary);
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 24px;
}
</style>
