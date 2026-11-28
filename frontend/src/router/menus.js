/**
 * 侧边栏菜单配置（按角色）
 * path：路由地址；icon：Element Plus 图标名；badge：需要显示角标的类型
 */
export const MENUS = {
  ADMIN: [
    { key: 'dashboard', path: '/admin/dashboard', title: '工作台', icon: 'HomeFilled' },
    {
      key: 'comm', title: '家校沟通', icon: 'ChatDotRound',
      children: [
        { key: 'notice', path: '/admin/notice', title: '通知中心', icon: 'Bell', badge: 'notices' },
        { key: 'notice-manage', path: '/admin/notice-manage', title: '通知发布', icon: 'Promotion' },
        { key: 'leave', path: '/admin/leave', title: '请假管理', icon: 'DocumentChecked' }
      ]
    },
    {
      key: 'score', title: '学业成绩', icon: 'TrendCharts',
      children: [
        { key: 'score', path: '/admin/score', title: '成绩查询', icon: 'Search' },
        { key: 'score-analysis', path: '/admin/score-analysis', title: '成绩分析', icon: 'DataAnalysis' },
        { key: 'score-entry', path: '/admin/score-entry', title: '成绩录入', icon: 'EditPen' },
        { key: 'exam', path: '/admin/exam', title: '考试管理', icon: 'Tickets' }
      ]
    },
    { key: 'homework', path: '/admin/homework', title: '作业管理', icon: 'Notebook' },
    { key: 'growth', path: '/admin/growth', title: '成长档案', icon: 'Collection' },
    {
      key: 'system', title: '系统管理', icon: 'Setting',
      children: [
        { key: 'users', path: '/admin/users', title: '账号管理', icon: 'User' },
        { key: 'classes', path: '/admin/classes', title: '班级管理', icon: 'School' },
        { key: 'base', path: '/admin/base', title: '基础数据', icon: 'Operation' },
        { key: 'logs', path: '/admin/logs', title: '操作日志', icon: 'List' }
      ]
    }
  ],
  TEACHER: [
    { key: 'dashboard', path: '/teacher/dashboard', title: '工作台', icon: 'HomeFilled' },
    {
      key: 'comm', title: '家校沟通', icon: 'ChatDotRound',
      children: [
        { key: 'notice', path: '/teacher/notice', title: '通知中心', icon: 'Bell', badge: 'notices' },
        { key: 'notice-manage', path: '/teacher/notice-manage', title: '通知发布', icon: 'Promotion' },
        { key: 'leave', path: '/teacher/leave', title: '请假审批', icon: 'DocumentChecked' },
        { key: 'message', path: '/teacher/message', title: '家校留言', icon: 'ChatLineRound', badge: 'messages' }
      ]
    },
    {
      key: 'score', title: '学业成绩', icon: 'TrendCharts',
      children: [
        { key: 'score-entry', path: '/teacher/score-entry', title: '成绩录入', icon: 'EditPen' },
        { key: 'score', path: '/teacher/score', title: '成绩查询', icon: 'Search' },
        { key: 'score-analysis', path: '/teacher/score-analysis', title: '成绩分析', icon: 'DataAnalysis' }
      ]
    },
    { key: 'homework', path: '/teacher/homework', title: '作业管理', icon: 'Notebook' },
    { key: 'growth', path: '/teacher/growth', title: '成长档案', icon: 'Collection' }
  ],
  PARENT: [
    { key: 'dashboard', path: '/parent/dashboard', title: '工作台', icon: 'HomeFilled' },
    { key: 'notice', path: '/parent/notice', title: '学校通知', icon: 'Bell', badge: 'notices' },
    { key: 'score', path: '/parent/score', title: '孩子成绩', icon: 'TrendCharts' },
    { key: 'homework', path: '/parent/homework', title: '作业情况', icon: 'Notebook' },
    { key: 'leave', path: '/parent/leave', title: '请假管理', icon: 'DocumentChecked' },
    { key: 'growth', path: '/parent/growth', title: '成长档案', icon: 'Collection' },
    { key: 'message', path: '/parent/message', title: '家校留言', icon: 'ChatLineRound', badge: 'messages' }
  ],
  STUDENT: [
    { key: 'dashboard', path: '/student/dashboard', title: '工作台', icon: 'HomeFilled' },
    { key: 'notice', path: '/student/notice', title: '学校通知', icon: 'Bell', badge: 'notices' },
    { key: 'score', path: '/student/score', title: '我的成绩', icon: 'TrendCharts' },
    { key: 'homework', path: '/student/homework', title: '我的作业', icon: 'Notebook' },
    { key: 'leave', path: '/student/leave', title: '我的请假', icon: 'DocumentChecked' },
    { key: 'growth', path: '/student/growth', title: '成长档案', icon: 'Collection' }
  ]
}
