<template>
  <div class="layout" :class="{ 'is-collapsed': collapsed }">
    <aside class="sidebar">
      <div class="brand" @click="router.push('/dashboard')">
        <div class="brand-mark">费</div>
        <div v-show="!collapsed" class="brand-text">
          <strong>费用报销审核</strong>
          <span>Expense Audit</span>
        </div>
      </div>

      <el-scrollbar class="sidebar-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="collapsed"
          :collapse-transition="false"
          router
          class="side-menu"
        >
          <template v-for="(item, index) in menuItems" :key="item.path">
            <div
              v-if="item.group && (index === 0 || menuItems[index - 1].group !== item.group)"
              v-show="!collapsed"
              class="menu-group"
            >
              {{ item.group }}
            </div>
            <el-menu-item :index="item.path">
              <el-icon>
                <component :is="item.icon" />
              </el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div v-show="!collapsed" class="sidebar-footer">
        <span class="dot" :class="dictStore.status" />
        {{ dictFooterText }}
      </div>
    </aside>

    <div class="main">
      <header class="topbar">
        <div class="topbar-left">
          <el-button text class="collapse-btn" @click="collapsed = !collapsed">
            <el-icon :size="18">
              <Fold v-if="!collapsed" />
              <Expand v-else />
            </el-icon>
          </el-button>

          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-for="crumb in breadcrumbs" :key="crumb.path">
              {{ crumb.title }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="topbar-right">
          <el-tooltip v-if="userStore.hasPermission('claim:add')" content="新建报销单" placement="bottom">
            <el-button type="primary" :icon="Plus" @click="router.push('/claim/create')">
              新建报销
            </el-button>
          </el-tooltip>

          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-entry">
              <el-avatar :size="30" class="user-avatar">{{ userStore.avatarText }}</el-avatar>
              <span class="user-name">{{ userStore.displayName }}</span>
              <el-icon :size="12"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  ID：{{ userStore.userId ?? '-' }}
                </el-dropdown-item>
                <el-dropdown-item divided command="refreshDict">
                  重新同步字典
                </el-dropdown-item>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <el-scrollbar class="content-scroll">
        <main class="content">
          <el-alert
            v-if="dictStore.failed"
            class="dict-alert"
            type="error"
            :closable="false"
            show-icon
            title="数据字典加载失败"
          >
            <div class="dict-alert-body">
              <span>
                {{ dictStore.error || '无法从后端获取字典' }}，状态与类型等标签将显示为原始编码。
              </span>
              <el-button
                link
                type="primary"
                :loading="dictStore.loading"
                @click="reloadDict"
              >
                重新加载
              </el-button>
            </div>
          </el-alert>

          <router-view v-slot="{ Component, route }">
            <transition name="fade-slide" mode="out-in">
              <component :is="Component" :key="route.fullPath" />
            </transition>
          </router-view>
        </main>
      </el-scrollbar>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, Expand, Fold, Plus } from '@element-plus/icons-vue'

import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()

const userStore = useUserStore()
const dictStore = useDictStore()

const collapsed = ref(false)

/** 由路由表派生侧边菜单：按当前用户权限过滤，避免菜单与路由两处维护 */
const menuItems = computed(() => {
  const layout = router.options.routes.find((item) => item.path === '/')
  return (layout?.children || [])
    .filter((item) => item.meta?.icon && !item.meta?.hidden)
    .filter((item) => userStore.hasPermission(item.meta?.permission))
    .map((item) => ({
      path: `/${item.path}`,
      title: item.meta.title,
      icon: item.meta.icon,
      group: item.meta.group || ''
    }))
})

/** 详情页等隐藏路由通过 meta.activeMenu 保持父级菜单高亮 */
const activeMenu = computed(() => route.meta.activeMenu || route.path)

const breadcrumbs = computed(() => {
  const list = []
  const active = route.meta.activeMenu

  if (active) {
    const parent = menuItems.value.find((item) => item.path === active)
    if (parent) list.push({ path: parent.path, title: parent.title })
  }

  if (route.meta.title) {
    list.push({ path: route.path, title: route.meta.title })
  }

  return list
})

/** 底部字典同步状态：文案随 status 变化，避免「已同步」与实际失败不一致 */
const dictFooterText = computed(() => {
  if (dictStore.status === 'ready') return `字典已同步 · ${dictStore.count} 项`
  if (dictStore.status === 'loading') return '字典同步中…'
  if (dictStore.status === 'error') return '字典同步失败'
  return '字典未加载'
})

async function reloadDict() {
  await dictStore.load(true)
  if (dictStore.ready) {
    ElMessage.success(`字典已同步 · ${dictStore.count} 项`)
  } else {
    ElMessage.error(dictStore.error || '字典加载失败')
  }
}

async function handleCommand(command) {
  if (command === 'logout') {
    try {
      await ElMessageBox.confirm('确认退出当前登录状态？', '退出登录', {
        type: 'warning',
        confirmButtonText: '退出',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }

    userStore.logout()
    ElMessage.success('已退出登录')
    router.replace('/login')
    return
  }

  if (command === 'refreshDict') {
    await reloadDict()
  }
}

onMounted(() => {
  // 路由守卫已在进入页面前拉取过，这里只是兜底：未就绪时才真正发请求
  dictStore.ensure()
})
</script>

<style scoped>
.layout {
  display: flex;
  height: 100%;
  background: var(--app-bg);
}

/* ---------------- 侧边栏 ---------------- */

.sidebar {
  display: flex;
  flex-direction: column;
  width: var(--app-sidebar-width);
  flex: 0 0 var(--app-sidebar-width);
  background: var(--app-surface);
  border-right: 1px solid var(--app-border);
  transition: width 0.2s ease, flex-basis 0.2s ease;
}

.layout.is-collapsed .sidebar {
  width: var(--app-sidebar-collapsed-width);
  flex-basis: var(--app-sidebar-collapsed-width);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  height: var(--app-header-height);
  padding: 0 16px;
  border-bottom: 1px solid var(--app-border);
  cursor: pointer;
  overflow: hidden;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex: 0 0 30px;
  border-radius: 8px;
  background: linear-gradient(135deg, #2f6bff, #5b8cff);
  color: #fff;
  font-size: 15px;
  font-weight: 700;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  white-space: nowrap;
}

.brand-text strong {
  font-size: 14px;
  color: var(--app-text);
}

.brand-text span {
  font-size: 11px;
  color: var(--app-text-muted);
  letter-spacing: 0.4px;
}

.sidebar-scroll {
  flex: 1;
  min-height: 0;
}

.side-menu {
  border-right: none;
  padding: 8px;
}

.menu-group {
  padding: 12px 12px 6px;
  font-size: 11px;
  letter-spacing: 0.6px;
  color: var(--app-text-muted);
  white-space: nowrap;
}

.side-menu :deep(.el-menu-item) {
  height: 42px;
  margin-bottom: 2px;
  border-radius: 8px;
  color: var(--app-text-secondary);
  font-size: 14px;
}

.side-menu :deep(.el-menu-item:hover) {
  background: #f1f4fb;
  color: var(--app-text);
}

.side-menu :deep(.el-menu-item.is-active) {
  background: var(--app-primary-light);
  color: var(--app-primary);
  font-weight: 600;
}

.sidebar-footer {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 12px 16px;
  border-top: 1px solid var(--app-border);
  font-size: 12px;
  color: var(--app-text-muted);
  white-space: nowrap;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--app-info);
}

/* 未加载为灰、同步中为黄、成功为绿、失败为红 */
.dot.ready {
  background: var(--app-success);
}

.dot.loading {
  background: var(--app-warning);
}

.dot.error {
  background: var(--app-danger);
}

/* ---------------- 主区域 ---------------- */

.main {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: var(--app-header-height);
  padding: 0 20px 0 8px;
  background: var(--app-surface);
  border-bottom: 1px solid var(--app-border);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.collapse-btn {
  color: var(--app-text-secondary);
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 8px;
  border-radius: 8px;
  cursor: pointer;
  outline: none;
}

.user-entry:hover {
  background: #f4f6fa;
}

.user-avatar {
  background: var(--app-primary-light);
  color: var(--app-primary);
  font-size: 13px;
  font-weight: 600;
}

.user-name {
  font-size: 14px;
  color: var(--app-text);
}

.content-scroll {
  flex: 1;
  min-height: 0;
}

.content {
  padding: 20px 24px 32px;
}

/* 字典加载失败提示：置于内容区顶部，避免依赖局部页面的容错 */
.dict-alert {
  margin-bottom: 12px;
}

.dict-alert-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
</style>
