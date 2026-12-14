<template>
  <div class="register-page">
    <div class="register-card">
      <header class="card-header">
        <div class="logo-mark">费</div>
        <h2>注册账号</h2>
        <p>注册后由管理员分配部门、职级与角色，方可提交报销单</p>
      </header>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        size="large"
        @keyup.enter="handleSubmit"
      >
        <el-form-item label="登录账号" prop="username">
          <el-input
            v-model.trim="form.username"
            placeholder="3 ~ 32 位，建议使用工号或姓名拼音"
            :prefix-icon="User"
            clearable
          />
        </el-form-item>

        <el-form-item label="登录密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="6 ~ 32 位"
            :prefix-icon="Lock"
            show-password
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            placeholder="请再次输入密码"
            :prefix-icon="Lock"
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
          {{ loading ? '提交中…' : '注 册' }}
        </el-button>
      </el-form>

      <footer class="card-footer">
        <span class="text-muted">已有账号？</span>
        <router-link to="/login">返回登录</router-link>
      </footer>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'

import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const formRef = ref(null)
const loading = ref(false)
const errorMessage = ref('')

const form = reactive({
  username: '',
  password: '',
  confirmPassword: ''
})

const validateConfirm = (_rule, value, callback) => {
  if (!value) return callback(new Error('请再次输入密码'))
  if (value !== form.password) return callback(new Error('两次输入的密码不一致'))
  return callback()
}

const rules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { min: 3, max: 32, message: '账号长度为 3 ~ 32 个字符', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z0-9_]+$/,
      message: '账号仅支持字母、数字与下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6 ~ 32 个字符', trigger: 'blur' }
  ],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }]
}

async function handleSubmit() {
  if (loading.value || !formRef.value) return

  errorMessage.value = ''

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.register({ username: form.username, password: form.password })
    ElMessage.success('注册成功，请使用该账号登录')
    router.replace({ path: '/login', query: { username: form.username } })
  } catch (error) {
    errorMessage.value = error?.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 40px 24px;
  background: radial-gradient(circle at 20% 0%, #eaf0ff 0%, var(--app-bg) 55%);
}

.register-card {
  width: 100%;
  max-width: 400px;
  padding: 36px 32px 28px;
  background: var(--app-surface);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius-lg);
  box-shadow: var(--app-shadow-lg);
}

.card-header {
  margin-bottom: 26px;
  text-align: center;
}

.logo-mark {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  margin: 0 auto 14px;
  border-radius: 12px;
  background: linear-gradient(135deg, #2f6bff, #5b8cff);
  color: #fff;
  font-size: 19px;
  font-weight: 700;
}

.card-header h2 {
  margin: 0 0 8px;
  font-size: 20px;
  font-weight: 600;
}

.card-header p {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--app-text-muted);
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  letter-spacing: 2px;
}

.card-footer {
  margin-top: 20px;
  font-size: 13px;
  text-align: center;
}
</style>
