<template>
  <div class="auth-page">
    <section class="auth-brand">
      <div class="brand-inner">
        <div class="logo">
          <span class="logo-mark">费</span>
          <span class="logo-text">Expense Audit</span>
        </div>

        <h1>基于规则引擎的<br />企业费用报销审核系统</h1>
        <p class="subtitle">
          发票 OCR 识别 · 费用标准校验 · 规则自动机审 · 多级审批流转
        </p>

        <ul class="feature-list">
          <li v-for="item in features" :key="item.title">
            <el-icon :size="16"><component :is="item.icon" /></el-icon>
            <div>
              <strong>{{ item.title }}</strong>
              <span>{{ item.desc }}</span>
            </div>
          </li>
        </ul>
      </div>

      <div class="brand-grid" aria-hidden="true" />
    </section>

    <section class="auth-form-panel">
      <div class="form-wrap">
        <header class="form-header">
          <h2>账号登录</h2>
          <p>请使用系统分配的账号登录，如需开通请联系财务管理员</p>
        </header>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @keyup.enter="handleSubmit"
        >
          <el-form-item label="账号" prop="username">
            <el-input
              v-model.trim="form.username"
              placeholder="请输入登录账号"
              :prefix-icon="User"
              autocomplete="username"
              clearable
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              autocomplete="current-password"
              show-password
            />
          </el-form-item>

          <el-alert
            v-if="errorMessage"
            :title="errorMessage"
            type="error"
            :closable="false"
            show-icon
            class="mb-16"
          />

          <el-button
            type="primary"
            class="submit-btn"
            :loading="loading"
            native-type="button"
            @click="handleSubmit"
          >
            {{ loading ? '登录中…' : '登 录' }}
          </el-button>
        </el-form>

        <footer class="form-footer">
          <span class="text-muted">还没有账号？</span>
          <router-link to="/register">立即注册</router-link>
        </footer>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { DocumentChecked, Lock, Stamp, Tickets, User } from '@element-plus/icons-vue'

import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref(null)
const loading = ref(false)
const errorMessage = ref('')

const form = reactive({
  username: '',
  password: ''
})

const rules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { min: 3, max: 32, message: '账号长度为 3 ~ 32 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6 ~ 32 个字符', trigger: 'blur' }
  ]
}

const features = [
  { icon: Tickets, title: '发票智能识别', desc: '上传即识别票面字段，自动查重' },
  { icon: DocumentChecked, title: '费用标准校验', desc: '按职级与城市级别实时比对限额' },
  { icon: Stamp, title: '多级审批流转', desc: '部门负责人 / 财务 / 总经理分级审批' }
]

function resolveRedirect() {
  const target = route.query.redirect
  if (typeof target === 'string' && target.startsWith('/') && !target.startsWith('//')) {
    return target
  }
  return '/dashboard'
}

async function handleSubmit() {
  if (loading.value || !formRef.value) return

  errorMessage.value = ''

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.login({ username: form.username, password: form.password })
    ElMessage.success(`欢迎回来，${userStore.displayName}`)
    router.replace(resolveRedirect())
  } catch (error) {
    // 后端业务失败（如「密码错误」）以 code=1 + message 返回，此处直接展示原文案
    errorMessage.value = error?.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  display: flex;
  min-height: 100%;
  background: var(--app-surface);
}

/* ---------------- 左侧品牌区 ---------------- */

.auth-brand {
  position: relative;
  display: flex;
  align-items: center;
  width: 52%;
  max-width: 720px;
  padding: 56px 64px;
  overflow: hidden;
  background: linear-gradient(150deg, #1b3b8f 0%, #2f6bff 55%, #4f86ff 100%);
  color: #fff;
}

.brand-inner {
  position: relative;
  z-index: 2;
  max-width: 460px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 44px;
}

.logo-mark {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.18);
  backdrop-filter: blur(4px);
  font-weight: 700;
}

.logo-text {
  font-size: 13px;
  letter-spacing: 1.2px;
  text-transform: uppercase;
  opacity: 0.85;
}

.auth-brand h1 {
  margin: 0 0 16px;
  font-size: 30px;
  line-height: 1.42;
  font-weight: 700;
  letter-spacing: 0.4px;
}

.subtitle {
  margin: 0 0 40px;
  font-size: 14px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.78);
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 20px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.feature-list li {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.feature-list .el-icon {
  margin-top: 3px;
  opacity: 0.9;
}

.feature-list strong {
  display: block;
  font-size: 14px;
  font-weight: 600;
}

.feature-list span {
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.68);
}

.brand-grid {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.06) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 70% 30%, #000 20%, transparent 78%);
}

/* ---------------- 右侧表单区 ---------------- */

.auth-form-panel {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
}

.form-wrap {
  width: 100%;
  max-width: 360px;
}

.form-header {
  margin-bottom: 28px;
}

.form-header h2 {
  margin: 0 0 8px;
  font-size: 22px;
  font-weight: 600;
  color: var(--app-text);
}

.form-header p {
  margin: 0;
  font-size: 13px;
  color: var(--app-text-muted);
  line-height: 1.7;
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  letter-spacing: 2px;
}

.form-footer {
  margin-top: 22px;
  font-size: 13px;
  text-align: center;
}

@media (max-width: 960px) {
  .auth-brand {
    display: none;
  }
}
</style>
