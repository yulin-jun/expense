import { createRouter, createWebHistory } from 'vue-router'

import BasicLayout from '@/layouts/BasicLayout.vue'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { isLoggedIn } from '@/utils/auth'

const APP_TITLE = import.meta.env.VITE_APP_TITLE || '费用报销审核系统'

/**
 * 路由表
 *
 * meta 约定：
 *   title      页面标题，同时用于 document.title 与菜单名
 *   icon       Element Plus 图标组件名，存在即进入侧边菜单
 *   group      侧边菜单分组标题（如「权限管理」）
 *   permission 访问所需权限标识（对应 /api/user/me 的 permissions）；缺省表示登录即可访问
 *   hidden     不在菜单中显示
 *   activeMenu 详情页等隐藏路由高亮的菜单路径
 *   public     无需登录即可访问
 */
const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', public: true, hidden: true }
  },
  {
    path: '/',
    component: BasicLayout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '工作台', icon: 'Odometer' }
      },
      {
        path: 'claim',
        name: 'ClaimList',
        component: () => import('@/views/claim/ClaimList.vue'),
        meta: { title: '我的报销', icon: 'Document' }
      },
      {
        path: 'claim/create',
        name: 'ClaimCreate',
        component: () => import('@/views/claim/ClaimForm.vue'),
        meta: { title: '新建报销', hidden: true, activeMenu: '/claim' }
      },
      {
        path: 'claim/:id(\\d+)',
        name: 'ClaimDetail',
        component: () => import('@/views/claim/ClaimDetail.vue'),
        meta: { title: '报销单详情', hidden: true, activeMenu: '/claim' }
      },
      {
        path: 'claim/:id(\\d+)/edit',
        name: 'ClaimEdit',
        component: () => import('@/views/claim/ClaimForm.vue'),
        meta: { title: '编辑报销', hidden: true, activeMenu: '/claim' }
      },
      {
        path: 'approval/todo',
        name: 'ApprovalTodo',
        component: () => import('@/views/approval/ApprovalTodo.vue'),
        meta: { title: '待我审批', icon: 'Stamp' }
      },
      {
        path: 'invoice',
        name: 'InvoicePool',
        component: () => import('@/views/invoice/InvoicePool.vue'),
        meta: {
          title: '发票池',
          icon: 'Tickets',
          permission: 'invoice:view'
        }
      },
      {
        path: 'company',
        name: 'OrgManage',
        component: () => import('@/views/company/OrgManage.vue'),
        meta: {
          title: '机构部门',
          icon: 'OfficeBuilding',
          permission: 'company:view'
        }
      },
      {
        path: 'standard',
        name: 'StandardList',
        component: () => import('@/views/Placeholder.vue'),
        meta: {
          title: '费用标准',
          icon: 'Coin',
          module: 'standard',
          desc: '住宿、餐饮、交通等限额标准，按「报销类型 + 费用类型 + 职级 + 城市级别」匹配。',
          tables: ['expense_standard']
        }
      },
      {
        path: 'rule',
        name: 'RuleList',
        component: () => import('@/views/Placeholder.vue'),
        meta: {
          title: '规则引擎',
          icon: 'SetUp',
          module: 'rule',
          desc: '机审规则与条件表达式配置、风险分值设置，以及规则执行日志追溯。',
          tables: ['rule', 'rule_condition', 'rule_execute_log']
        }
      },
      {
        path: 'system/users',
        name: 'UserManage',
        component: () => import('@/views/system/UserManage.vue'),
        meta: {
          title: '人员管理',
          icon: 'UserFilled',
          group: '权限管理',
          permission: 'user:view'
        }
      },
      {
        path: 'system/role-manage',
        name: 'RoleManage',
        component: () => import('@/views/system/RoleManage.vue'),
        meta: {
          title: '角色管理',
          icon: 'Key',
          group: '权限管理',
          permission: 'user:view'
        }
      },
      {
        path: 'system/roles',
        name: 'RolePermission',
        component: () => import('@/views/system/RolePermission.vue'),
        meta: {
          title: '角色权限',
          icon: 'Lock',
          group: '权限管理',
          permission: 'user:view'
        }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { title: '页面不存在', public: true, hidden: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach(async (to) => {
  const dictStore = useDictStore()
  const userStore = useUserStore()
  const logged = isLoggedIn()

  // 未登录（含令牌失效被重定向）：先清空字典与用户资料，避免换账号后复用上一会话数据
  if (!logged) {
    dictStore.reset()
    userStore.logout()

    if (!to.meta.public) {
      return {
        path: '/login',
        query: to.fullPath === '/' ? {} : { redirect: to.fullPath }
      }
    }

    return true
  }

  // 已登录访问登录页，直接回到工作台
  if (to.path === '/login') {
    return { path: '/dashboard' }
  }

  // 首次进入受保护页面时加载资料与权限（失败不阻塞，仅权限为空）
  if (!userStore.profileLoaded) await userStore.loadProfile()

  // 页面权限校验：无权限回工作台
  if (to.meta.permission && !userStore.hasPermission(to.meta.permission)) {
    return { path: '/dashboard' }
  }

  // 进入受保护页面前确保字典就绪，保证首屏渲染即可拿到中文标签。
  // load() 不会 reject：接口失败时 status 置 error 并保留旧数据，由布局层提示与重试。
  if (!dictStore.ready) await dictStore.load()

  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · ${APP_TITLE}` : APP_TITLE
})

// 重新构建后旧页面持有的 chunk 文件名已不存在，动态导入失败时整页刷新获取最新入口
router.onError((error, to) => {
  const message = String(error?.message || error)
  const chunkFailed = /Failed to fetch dynamically imported module|Importing a module script failed|error loading dynamically imported module/i.test(
    message
  )
  if (!chunkFailed) return

  const last = Number(sessionStorage.getItem('chunk_reload_at') || 0)
  // 10 秒内只重试一次，避免资源确实缺失时循环刷新
  if (Date.now() - last < 10000) return
  sessionStorage.setItem('chunk_reload_at', String(Date.now()))
  window.location.assign(to?.fullPath || window.location.pathname)
})

export default router
