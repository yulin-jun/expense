import { createRouter, createWebHistory } from 'vue-router'

import BasicLayout from '@/layouts/BasicLayout.vue'
import { useDictStore } from '@/stores/dict'
import { isLoggedIn } from '@/utils/auth'

const APP_TITLE = import.meta.env.VITE_APP_TITLE || '费用报销审核系统'

/**
 * 路由表
 *
 * meta 约定：
 *   title      页面标题，同时用于 document.title 与菜单名
 *   icon       Element Plus 图标组件名，存在即进入侧边菜单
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
    path: '/register',
    name: 'Register',
    component: () => import('@/views/Register.vue'),
    meta: { title: '注册', public: true, hidden: true }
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
        component: () => import('@/views/Placeholder.vue'),
        meta: {
          title: '发票池',
          icon: 'Tickets',
          module: 'invoice',
          desc: '发票集中管理与 OCR 识别结果查看，供报销单引用并做重复报销校验。',
          tables: ['invoice', 'invoice_item', 'ocr_record']
        }
      },
      {
        path: 'project',
        name: 'ProjectList',
        component: () => import('@/views/Placeholder.vue'),
        meta: {
          title: '项目费用',
          icon: 'Folder',
          module: 'project',
          desc: '项目预算执行情况跟踪，报销单可按项目归集费用并校验预算余额。',
          tables: ['project']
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
  const logged = isLoggedIn()

  // 未登录（含令牌失效被重定向）：先清空字典，避免换账号后复用上一会话数据
  if (!logged) {
    dictStore.reset()

    if (!to.meta.public) {
      return {
        path: '/login',
        query: to.fullPath === '/' ? {} : { redirect: to.fullPath }
      }
    }

    return true
  }

  // 已登录访问登录/注册页，直接回到工作台
  if (to.path === '/login' || to.path === '/register') {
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

export default router
