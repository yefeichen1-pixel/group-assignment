import { get, post, put, del, upload, download } from './request'

// ====================================================================
// 按模块划分的接口定义（与后端 Controller 一一对应）
// ====================================================================

/** 认证与个人中心 */
export const authApi = {
  login: (data) => post('/auth/login', data),
  me: () => get('/auth/me'),
  changePassword: (data) => put('/auth/password', data),
  updateProfile: (data) => put('/auth/profile', data)
}

/** 公共数据 */
export const commonApi = {
  classes: () => get('/common/classes'),
  grades: () => get('/common/grades'),
  subjects: () => get('/common/subjects'),
  terms: () => get('/common/terms'),
  currentTerm: () => get('/common/current-term'),
  students: (classId) => get('/common/students', { classId }),
  studentFamily: (studentId) => get('/common/student-family', { studentId }),
  teachers: () => get('/common/teachers'),
  teachings: (params) => get('/common/teachings', params),
  myTeachings: () => get('/common/my-teachings'),
  badges: () => get('/common/badges')
}

/** 首页看板 */
export const dashboardApi = {
  dashboard: () => get('/dashboard')
}

/** 通知中心（站内消息） */
export const notificationApi = {
  page: (params) => get('/notifications', params),
  unreadCount: () => get('/notifications/unread-count'),
  readAll: () => put('/notifications/read-all'),
  read: (id) => put(`/notifications/${id}/read`),
  remove: (id) => del(`/notifications/${id}`)
}

/** 文件 */
export const fileApi = {
  upload: (file) => upload('/files/upload', file)
}

/** 通知发布 */
export const noticeApi = {
  inbox: (params) => get('/notices', params),
  mine: (params) => get('/notices/mine', params),
  unreadCount: () => get('/notices/unread-count'),
  detail: (id) => get(`/notices/${id}`),
  create: (data) => post('/notices', data),
  update: (id, data) => put(`/notices/${id}`, data),
  publish: (id) => put(`/notices/${id}/publish`),
  withdraw: (id) => put(`/notices/${id}/withdraw`),
  top: (id, top) => put(`/notices/${id}/top`, null, { params: { top } }),
  remove: (id) => del(`/notices/${id}`),
  readStats: (id) => get(`/notices/${id}/read-stats`),
  remind: (id) => post(`/notices/${id}/remind`)
}

/** 考试与成绩 */
export const scoreApi = {
  exams: (params) => get('/exams', params),
  examDetail: (id) => get(`/exams/${id}`),
  saveExam: (id, data) => (id ? put(`/exams/${id}`, data) : post('/exams', data)),
  publishExam: (id) => put(`/exams/${id}/publish`),
  unpublishExam: (id) => put(`/exams/${id}/unpublish`),
  removeExam: (id) => del(`/exams/${id}`),
  entry: (params) => get('/scores/entry', params),
  saveBatch: (data) => post('/scores/batch', data),
  importScores: (file, params) => upload('/scores/import', file, 'file', params),
  importTemplate: (params, fileName) => download('/scores/import-template', params, fileName),
  exportClass: (params, fileName) => download('/scores/export', params, fileName),
  classScores: (params) => get('/scores/list', params),
  analysis: (params) => get('/scores/analysis', params),
  classCompare: (examId) => get('/scores/class-compare', { examId }),
  myExams: () => get('/scores/my-exams'),
  my: (examId, studentId) => get('/scores/my', { examId, studentId }),
  trend: (params) => get('/scores/trend', params),
  report: (params) => get('/scores/report', params)
}

/** 作业 */
export const homeworkApi = {
  page: (params) => get('/homework', params),
  detail: (id) => get(`/homework/${id}`),
  create: (data) => post('/homework', data),
  update: (id, data) => put(`/homework/${id}`, data),
  remove: (id) => del(`/homework/${id}`),
  submissions: (id) => get(`/homework/${id}/submissions`),
  review: (id, data) => put(`/homework/submissions/${id}/review`, data),
  submit: (id, data) => post(`/homework/${id}/submit`, data),
  urge: (id) => post(`/homework/${id}/urge`)
}

/** 请假 */
export const leaveApi = {
  page: (params) => get('/leaves', params),
  stats: () => get('/leaves/stats'),
  exportExcel: (params) => download('/leaves/export', params, '请假记录.xlsx'),
  detail: (id) => get(`/leaves/${id}`),
  apply: (data) => post('/leaves', data),
  withdraw: (id) => put(`/leaves/${id}/withdraw`),
  ack: (id) => post(`/leaves/${id}/ack`),
  approve: (id, comment) => post(`/leaves/${id}/approve`, { comment }),
  reject: (id, comment) => post(`/leaves/${id}/reject`, { comment })
}

/** 成长档案 */
export const growthApi = {
  categories: () => get('/growth/categories'),
  overview: (studentId) => get('/growth/overview', { studentId }),
  records: (params) => get('/growth/records', params),
  recordDetail: (id) => get(`/growth/records/${id}`),
  saveRecord: (id, data) => (id ? put(`/growth/records/${id}`, data) : post('/growth/records', data)),
  removeRecord: (id) => del(`/growth/records/${id}`),
  comments: (params) => get('/growth/comments', params),
  saveComment: (id, data) => (id ? put(`/growth/comments/${id}`, data) : post('/growth/comments', data)),
  publishComment: (id) => put(`/growth/comments/${id}/publish`),
  removeComment: (id) => del(`/growth/comments/${id}`)
}

/** 互动留言 */
export const messageApi = {
  threads: (params) => get('/messages/threads', params),
  unreadCount: () => get('/messages/unread-count'),
  detail: (id) => get(`/messages/threads/${id}`),
  create: (data) => post('/messages/threads', data),
  reply: (id, data) => post(`/messages/threads/${id}/replies`, data),
  close: (id) => put(`/messages/threads/${id}/close`)
}

/** 系统管理（管理员） */
export const adminApi = {
  users: (params) => get('/admin/users', params),
  saveUser: (id, data) => (id ? put(`/admin/users/${id}`, data) : post('/admin/users', data)),
  removeUser: (id) => del(`/admin/users/${id}`),
  resetPassword: (id) => put(`/admin/users/${id}/reset-password`),
  changeStatus: (id, status) => put(`/admin/users/${id}/status`, null, { params: { status } }),
  userTemplate: () => download('/admin/users/import-template', {}, '学生导入模板.xlsx'),
  importStudents: (file, classId) => upload('/admin/users/import', file, 'file', { classId }),
  exportUsers: (role) => download('/admin/users/export', { role }, '账号列表.xlsx'),
  classes: (params) => get('/admin/classes', params),
  saveClass: (id, data) => (id ? put(`/admin/classes/${id}`, data) : post('/admin/classes', data)),
  removeClass: (id) => del(`/admin/classes/${id}`),
  classStudents: (id) => get(`/admin/classes/${id}/students`),
  subjects: () => get('/admin/subjects'),
  saveSubject: (id, data) => (id ? put(`/admin/subjects/${id}`, data) : post('/admin/subjects', data)),
  removeSubject: (id) => del(`/admin/subjects/${id}`),
  saveTerm: (id, data) => (id ? put(`/admin/terms/${id}`, data) : post('/admin/terms', data)),
  removeTerm: (id) => del(`/admin/terms/${id}`),
  setCurrentTerm: (id) => put(`/admin/terms/${id}/current`),
  teachings: (params) => get('/admin/teachings', params),
  saveTeachings: (data) => post('/admin/teachings', data),
  removeTeaching: (id) => del(`/admin/teachings/${id}`),
  logs: (params) => get('/admin/logs', params)
}
