import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore, homeOf, ROLE_PATH } from '@/stores/user'

const MainLayout = () => import('@/layouts/MainLayout.vue')

/**
 * 为多个角色注册同一个页面组件。
 * 例：roleRoute(['PARENT', 'STUDENT'], '/homework', HomeworkFamily, '作业情况')
 * 生成 /parent/homework 与 /student/homework 两条路由，仅对应角色可访问。
 */
const roleRoute = (roles, path, component, title, extra = {}) =>
  roles.map((r) => ({
    path: `/${ROLE_PATH[r]}${path}`,
    name: `${ROLE_PATH[r]}${path.replace(/\//g, '-')}`,
    component,
    meta: { title, roles: [r], ...extra }
  }))

// 所有角色共用的页面（不区分角色前缀）
const common = [
  { path: '/profile', name: 'profile', component: () => import('@/views/profile/ProfileView.vue'), meta: { title: '个人中心' } },
  { path: '/notifications', name: 'notifications', component: () => import('@/views/notifications/NotificationView.vue'), meta: { title: '消息中心' } }
]

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: MainLayout,
    redirect: () => homeOf(useUserStore().role),
    children: [
      // ---------- 首页看板 ----------
      ...roleRoute(['ADMIN'], '/dashboard', () => import('@/views/dashboard/AdminDashboard.vue'), '工作台'),
      ...roleRoute(['TEACHER'], '/dashboard', () => import('@/views/dashboard/TeacherDashboard.vue'), '工作台'),
      ...roleRoute(['PARENT', 'STUDENT'], '/dashboard', () => import('@/views/dashboard/FamilyDashboard.vue'), '工作台'),

      // ---------- 通知发布 ----------
      ...roleRoute(['ADMIN', 'TEACHER', 'PARENT', 'STUDENT'], '/notice', () => import('@/views/notice/NoticeInbox.vue'), '通知中心'),
      ...roleRoute(['ADMIN', 'TEACHER', 'PARENT', 'STUDENT'], '/notice/:id', () => import('@/views/notice/NoticeDetail.vue'), '通知详情'),
      ...roleRoute(['ADMIN', 'TEACHER'], '/notice-manage', () => import('@/views/notice/NoticePublish.vue'), '通知发布'),

      // ---------- 学业成绩 ----------
      ...roleRoute(['PARENT'], '/score', () => import('@/views/score/ScoreFamily.vue'), '孩子成绩'),
      ...roleRoute(['STUDENT'], '/score', () => import('@/views/score/ScoreFamily.vue'), '我的成绩'),
      ...roleRoute(['ADMIN', 'TEACHER'], '/score-entry', () => import('@/views/score/ScoreEntry.vue'), '成绩录入'),
      ...roleRoute(['ADMIN', 'TEACHER'], '/score', () => import('@/views/score/ScoreQuery.vue'), '成绩查询'),
      ...roleRoute(['ADMIN', 'TEACHER'], '/score-analysis', () => import('@/views/score/ScoreAnalysis.vue'), '成绩分析'),
      ...roleRoute(['ADMIN'], '/exam', () => import('@/views/score/ExamManage.vue'), '考试管理'),

      // ---------- 作业推送 ----------
      ...roleRoute(['PARENT', 'STUDENT'], '/homework', () => import('@/views/homework/HomeworkFamily.vue'), '作业情况'),
      ...roleRoute(['ADMIN', 'TEACHER'], '/homework', () => import('@/views/homework/HomeworkManage.vue'), '作业管理'),

      // ---------- 请假审批 ----------
      ...roleRoute(['PARENT'], '/leave', () => import('@/views/leave/LeaveFamily.vue'), '请假管理'),
      ...roleRoute(['STUDENT'], '/leave', () => import('@/views/leave/LeaveFamily.vue'), '我的请假'),
      ...roleRoute(['ADMIN'], '/leave', () => import('@/views/leave/LeaveManage.vue'), '请假管理'),
      ...roleRoute(['TEACHER'], '/leave', () => import('@/views/leave/LeaveManage.vue'), '请假审批'),

      // ---------- 成长档案 ----------
      ...roleRoute(['PARENT', 'STUDENT'], '/growth', () => import('@/views/growth/GrowthFamily.vue'), '成长档案'),
      ...roleRoute(['ADMIN', 'TEACHER'], '/growth', () => import('@/views/growth/GrowthManage.vue'), '成长档案'),

      // ---------- 互动留言 ----------
      ...roleRoute(['PARENT', 'TEACHER'], '/message', () => import('@/views/message/MessageView.vue'), '家校留言'),

      // ---------- 系统管理 ----------
      ...roleRoute(['ADMIN'], '/users', () => import('@/views/admin/UserManage.vue'), '账号管理'),
      ...roleRoute(['ADMIN'], '/classes', () => import('@/views/admin/ClassManage.vue'), '班级管理'),
      ...roleRoute(['ADMIN'], '/base', () => import('@/views/admin/BaseDataManage.vue'), '基础数据'),
      ...roleRoute(['ADMIN'], '/logs', () => import('@/views/admin/LogView.vue'), '操作日志'),

      ...common
    ]
  },
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('@/views/error/ErrorPage.vue'),
    props: { code: 403, title: '无访问权限', message: '抱歉，您没有权限访问该页面' },
    meta: { title: '无权限' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/error/ErrorPage.vue'),
    props: { code: 404, title: '页面不存在', message: '抱歉，您访问的页面不存在' },
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

/** 全局前置守卫：登录校验 + 角色校验 */
router.beforeEach(async (to) => {
  const store = useUserStore()
  if (to.path === '/login') {
    // 已登录访问登录页 → 跳转首页
    if (store.token) {
      try {
        if (!store.user) await store.fetchMe()
        return homeOf(store.role)
      } catch (e) {
        store.logout()
      }
    }
    return true
  }
  if (to.name === 'not-found' || to.name === 'forbidden') {
    return true
  }
  if (!store.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!store.user) {
    try {
      await store.fetchMe()
    } catch (e) {
      store.logout()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }
  if (to.meta.roles && !to.meta.roles.includes(store.role)) {
    return '/403'
  }
  return true
})

/** 页面标题 */
router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 家校协同智慧互通平台` : '家校协同智慧互通平台'
})

export default router
