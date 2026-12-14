<template>
  <div class="not-found">
    <div class="code">404</div>
    <h1>页面不存在</h1>
    <p>访问的地址 <code>{{ route.fullPath }}</code> 未在路由表中注册。</p>
    <div class="actions">
      <el-button type="primary" @click="router.replace('/dashboard')">回到工作台</el-button>
      <el-button @click="router.back()">返回上一页</el-button>
    </div>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
</script>

<style scoped>
.not-found {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  padding: 40px;
  text-align: center;
}

.code {
  font-size: 88px;
  font-weight: 700;
  line-height: 1;
  letter-spacing: 2px;
  background: linear-gradient(135deg, #2f6bff, #7ea6ff);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

h1 {
  margin: 16px 0 8px;
  font-size: 20px;
  font-weight: 600;
}

p {
  margin: 0 0 24px;
  font-size: 13px;
  color: var(--app-text-muted);
}

code {
  padding: 1px 6px;
  border-radius: 4px;
  background: #f1f4fb;
  font-family: 'JetBrains Mono', Consolas, monospace;
}

.actions {
  display: flex;
  gap: 10px;
}
</style>
