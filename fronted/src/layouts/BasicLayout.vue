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
          <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path">
            <el-icon>
              <component :is="item.icon" />
            </el-icon>
            <template #title>{{ item.title }}</template>
          </el-menu-item>
        </el-menu>
      </el-scrollbar>

      <div v-show="!collapsed" class="sidebar-footer">
        <span class="dot" :class="dictStore.source" />
        {{
          dictStore.source === 'remote'
            ? `字典已同步 · ${dictCount} 项`
            : '字典使用本地兜底值'
        }}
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
          <el-tooltip content="新建报销单" placement="bottom">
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

/** 由路由表派生侧边菜单，避免菜单与路由两处维护 */
const menuItems = computed(() => {
  const layout = router.options.routes.find((item) => item.path === '/')
  return (layout?.children || [])
    .filter((item) => item.meta?.icon && !item.meta?.hidden)
    .map((item) => ({
      path: `/${item.path}`,
      title: item.meta.title,
      icon: item.meta.icon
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

const dictCount = computed(() =>
  Object.values(dictStore.dicts).reduce((acc, items) => acc + (items?.length || 0), 0)
)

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
    await dictStore.load(true)
    if (dictStore.source === 'remote') {
      ElMessage.success('字典已与后端同步')
    } else {
      ElMessage.warning('字典接口不可用，继续使用本地兜底值')
    }
  }
}

onMounted(() => {
  // 布局挂载即代表登录态有效，此时拉取字典；失败会静默降级
  dictStore.load()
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
  background: var(--app-warning);
}

.dot.remote {
  background: var(--app-success);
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
</style>
