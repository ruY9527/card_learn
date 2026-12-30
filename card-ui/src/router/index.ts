import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/store/user'
import { generateRoutesFromMenus } from './dynamicRoutes'

const routes: RouteRecordRaw[] = [
  // ===== 公开路由 =====
  {
    path: '/',
    name: 'Portal',
    component: () => import('@/views/portal/index.vue'),
    meta: { title: '首页', public: true }
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/forgot-password',
    name: 'ForgotPassword',
    component: () => import('@/views/forgot-password/index.vue'),
    meta: { title: '忘记密码', public: true }
  },
  {
    path: '/auth/activate',
    name: 'Activate',
    component: () => import('@/views/activate/index.vue'),
    meta: { title: '账号激活', public: true }
  },

  // ===== 学习中心（普通用户） =====
  {
    path: '/learn',
    name: 'LearnLayout',
    component: () => import('@/views/learn/layout.vue'),
    redirect: '/learn/home',
    children: [
      {
        path: 'home',
        name: 'LearnHome',
        component: () => import('@/views/learn/index.vue'),
        meta: { title: '学习中心' }
      },
      {
        path: 'study',
        name: 'LearnStudy',
        component: () => import('@/views/learn/study/index.vue'),
        meta: { title: '刷知识卡片' }
      },
      {
        path: 'study/deck/:deckId',
        name: 'LearnStudyDeck',
        component: () => import('@/views/learn/study/deck.vue'),
        meta: { title: '卡组专项刷卡' }
      },
      {
        path: 'study/:subjectId',
        name: 'LearnStudySubject',
        component: () => import('@/views/learn/study/index.vue'),
        meta: { title: '刷知识卡片' }
      },
      {
        path: 'heatmap',
        name: 'LearnHeatmap',
        component: () => import('@/views/learn/heatmap/index.vue'),
        meta: { title: '学习天数' }
      },
      {
        path: 'chapters',
        name: 'LearnChapters',
        component: () => import('@/views/learn/chapter/index.vue'),
        meta: { title: '按章节学习' }
      },
      {
        path: 'wrong-book',
        name: 'LearnWrongBook',
        component: () => import('@/views/learn/wrong-book/index.vue'),
        meta: { title: '错题本与卡组' }
      },
      {
        path: 'wrong-book/print',
        name: 'LearnWrongBookPrint',
        component: () => import('@/views/learn/wrong-book/print.vue'),
        meta: { title: '错题/收藏 A4 打印讲义' }
      },
      {
        path: 'quiz',
        name: 'LearnQuiz',
        component: () => import('@/views/learn/quiz/index.vue'),
        meta: { title: '考前冲刺快测' }
      },
      {
        path: 'review',
        name: 'LearnReview',
        component: () => import('@/views/learn/review/index.vue'),
        meta: { title: '智能复习计划' }
      },
      {
        path: 'history',
        name: 'LearnHistory',
        component: () => import('@/views/learn/history/index.vue'),
        meta: { title: '学习历史与笔记' }
      },
      {
        path: 'stats',
        name: 'LearnStats',
        component: () => import('@/views/learn/stats/index.vue'),
        meta: { title: '学习报告与激励' }
      },
      {
        path: 'roadmap',
        name: 'LearnRoadmap',
        component: () => import('@/views/learn/roadmap/index.vue'),
        meta: { title: '自适应备考路线图' }
      },
      {
        path: 'exam',
        name: 'LearnExam',
        component: () => import('@/views/learn/exam/index.vue'),
        meta: { title: '真题模考中心' }
      },
      {
        path: 'question-bank',
        name: 'LearnQuestionBank',
        component: () => import('@/views/learn/question-bank/index.vue'),
        meta: { title: '题库与真题专练' }
      },
      {
        path: 'graph',
        name: 'LearnGraph',
        component: () => import('@/views/learn/graph/index.vue'),
        meta: { title: '知识关联图谱' }
      },
      {
        path: 'plaza',
        name: 'LearnPlaza',
        component: () => import('@/views/learn/plaza/index.vue'),
        meta: { title: '卡组广场与自习室' }
      },
      {
        path: 'audio',
        name: 'LearnAudio',
        component: () => import('@/views/learn/audio/index.vue'),
        meta: { title: '通勤语音听背' }
      },
      {
        path: 'sprint',
        name: 'LearnSprint',
        component: () => import('@/views/learn/sprint/index.vue'),
        meta: { title: '考前高危预测与速查讲义' }
      },
      {
        path: 'sprint/print',
        name: 'LearnSprintPrint',
        component: () => import('@/views/learn/sprint/print.vue'),
        meta: { title: 'A4 考前打印讲义' }
      },
      {
        path: 'focus',
        name: 'LearnFocus',
        component: () => import('@/views/learn/focus/index.vue'),
        meta: { title: '专注番茄钟' }
      },
      {
        path: 'ai-hub',
        name: 'LearnAiHub',
        component: () => import('@/views/learn/ai-hub/index.vue'),
        meta: { title: '多模型 AI 协同工作台' }
      }
    ]
  },

  // ===== 管理后台（动态路由，子路由由后端菜单驱动） =====
  {
    path: '/admin',
    name: 'AdminLayout',
    component: () => import('@/views/layout/index.vue'),
    redirect: '/admin/dashboard',
    children: [
      {
        path: 'chapter',
        name: 'AdminChapter',
        component: () => import('@/views/content/chapter/index.vue'),
        meta: { title: '章节管理' }
      },
      {
        path: 'pipeline',
        name: 'AdminPipeline',
        component: () => import('@/views/content/pipeline/index.vue'),
        meta: { title: '教材抽卡流水线' }
      },
      {
        path: 'transfer',
        name: 'AdminTransfer',
        component: () => import('@/views/content/transfer/index.vue'),
        meta: { title: '导入导出中心' }
      },
      {
        path: 'quality',
        name: 'AdminQuality',
        component: () => import('@/views/content/quality/index.vue'),
        meta: { title: '题库健康度巡检' }
      },
      {
        path: 'exam',
        name: 'AdminExam',
        component: () => import('@/views/content/exam/index.vue'),
        meta: { title: '真题试卷管理' }
      },
      {
        path: 'question-bank',
        name: 'AdminQuestionBank',
        component: () => import('@/views/content/question-bank/index.vue'),
        meta: { title: '统一题库与题源' }
      },
      {
        path: 'contribution',
        name: 'AdminContribution',
        component: () => import('@/views/feedback/contribution/index.vue'),
        meta: { title: '共创审核与激励' }
      },
      {
        path: 'ops',
        name: 'AdminOpsOverview',
        component: () => import('@/views/stats/ops/index.vue'),
        meta: { title: '运营可观测总览' }
      },
      {
        path: 'graph',
        name: 'AdminKnowledgeGraph',
        component: () => import('@/views/content/graph/index.vue'),
        meta: { title: '知识图谱管理' }
      },
      {
        path: 'community',
        name: 'AdminCommunityGovernance',
        component: () => import('@/views/community/index.vue'),
        meta: { title: '广场与自习室' }
      },
      {
        path: 'system/learn-config',
        name: 'AdminLearnConfig',
        component: () => import('@/views/system/learn-config/index.vue'),
        meta: { title: '学习端配置中心' }
      }
    ]
  },
  // 404 兜底：放到最后，未匹配路由统一回落
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    redirect: '/'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 标记是否已加载过菜单（避免重复加载）
export let menuLoaded = false

export function setMenuLoaded(value: boolean) {
  menuLoaded = value
}

// 安全解析本地角色，避免损坏的 localStorage 数据导致守卫崩溃
function getLocalRoles(): string[] {
  try {
    const userInfoStr = localStorage.getItem('userInfo')
    const info = userInfoStr ? JSON.parse(userInfoStr) : null
    return info?.roles || []
  } catch {
    return []
  }
}

// 路由守卫
router.beforeEach(async (to, _from, next) => {
  document.title = `${to.meta.title || '首页'} - Card Learn 全学段智能闪卡平台`
  const token = localStorage.getItem('token')

  // 公开路由
  if (to.meta.public || to.path === '/') {
    if (token) {
      const isAdmin = getLocalRoles().includes('admin')
      // 已登录用户访问公开页，重定向到对应首页
      if (to.path === '/login' || to.path === '/' || to.path === '/forgot-password') {
        next(isAdmin ? '/admin/dashboard' : '/learn')
        return
      }
    }
    next()
    return
  }

  // 需要登录的路由
  if (!token) {
    next('/login')
    return
  }

  // 已登录，访问登录页则重定向
  if (to.path === '/login') {
    next(getLocalRoles().includes('admin') ? '/admin/dashboard' : '/learn')
    return
  }

  // 管理后台角色守卫：非管理员访问 /admin/* 回落学习中心
  if (to.path.startsWith('/admin') && !getLocalRoles().includes('admin')) {
    next('/learn')
    return
  }

  // 动态路由尚未加载，先加载再导航
  if (!menuLoaded) {
    try {
      const userStore = useUserStore()
      let menuData = userStore.menus
      if (!menuData || menuData.length === 0) {
        menuData = await userStore.fetchMenus()
      }
      const dynamicRoutes = generateRoutesFromMenus(menuData)
      const addedNames: string[] = []
      for (const route of dynamicRoutes) {
        router.addRoute('AdminLayout', route)
        if (route.name) {
          addedNames.push(route.name as string)
        }
      }
      userStore.addDynamicRouteNames(addedNames)
      menuLoaded = true
      // 使用 next({ ...to }) 确保新添加的路由被匹配
      next({ ...to, replace: true })
      return
    } catch (error) {
      console.error('加载菜单失败:', error)
      // token 可能已过期，清除并跳转登录
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      next('/login')
      return
    }
  }

  next()
})

export default router
