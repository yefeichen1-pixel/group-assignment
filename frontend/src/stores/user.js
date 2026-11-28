import { defineStore } from 'pinia'
import { authApi, commonApi } from '@/api'
import { TOKEN_KEY } from '@/api/request'

/** 角色对应的路由前缀与中文名称 */
export const ROLE_PATH = { ADMIN: 'admin', TEACHER: 'teacher', PARENT: 'parent', STUDENT: 'student' }
export const ROLE_LABEL = { ADMIN: '学校管理员', TEACHER: '教师', PARENT: '家长', STUDENT: '学生' }

/** 角色首页地址 */
export const homeOf = (role) => `/${ROLE_PATH[role] || 'student'}/dashboard`

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: null,
    /** 顶栏角标：站内消息、未读通知、未读留言 */
    badges: { notifications: 0, notices: 0, messages: 0 },
    sidebarCollapsed: false,
    mobileMenuVisible: false
  }),
  getters: {
    role: (state) => state.user?.role || '',
    rolePath: (state) => ROLE_PATH[state.user?.role] || '',
    roleLabel: (state) => ROLE_LABEL[state.user?.role] || '',
    isFamily: (state) => state.user?.role === 'STUDENT' || state.user?.role === 'PARENT',
    isParent: (state) => state.user?.role === 'PARENT',
    isStudent: (state) => state.user?.role === 'STUDENT',
    isTeacher: (state) => state.user?.role === 'TEACHER',
    isAdmin: (state) => state.user?.role === 'ADMIN',
    displayName: (state) => state.user?.realName || state.user?.username || '',
    /** 孩子的称呼（家长视角） */
    childName: (state) => state.user?.studentName || '孩子'
  },
  actions: {
    async login(form) {
      const data = await authApi.login(form)
      this.token = data.token
      this.user = data.user
      localStorage.setItem(TOKEN_KEY, data.token)
      return data.user
    },
    async fetchMe() {
      this.user = await authApi.me()
      return this.user
    },
    async fetchBadges() {
      try {
        this.badges = await commonApi.badges()
      } catch (e) {
        // 角标获取失败不影响主流程
      }
    },
    logout() {
      this.token = ''
      this.user = null
      this.badges = { notifications: 0, notices: 0, messages: 0 }
      localStorage.removeItem(TOKEN_KEY)
    }
  }
})
