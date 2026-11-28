/**
 * 业务字典：编码 → { label 中文名, type 标签颜色 }
 * type 取值：primary / success / warning / danger / info
 */
const item = (label, type = 'info') => ({ label, type })

export const ROLE = {
  ADMIN: item('学校管理员', 'danger'),
  TEACHER: item('教师', 'primary'),
  STUDENT: item('学生', 'success'),
  PARENT: item('家长', 'warning')
}

export const NOTICE_TYPE = {
  SCHOOL: item('学校公告', 'primary'),
  GRADE: item('年级通知', 'warning'),
  CLASS: item('班级通知', 'success'),
  ACTIVITY: item('活动通知', 'danger'),
  URGENT: item('紧急通知', 'danger')
}

export const NOTICE_STATUS = {
  DRAFT: item('草稿', 'info'),
  PUBLISHED: item('已发布', 'success'),
  WITHDRAWN: item('已撤回', 'warning')
}

export const SCOPE_TYPE = {
  ALL: item('全校', 'primary'),
  GRADE: item('年级', 'warning'),
  CLASS: item('班级', 'success')
}

export const EXAM_TYPE = {
  MONTHLY: item('月考', 'primary'),
  MIDTERM: item('期中', 'warning'),
  FINAL: item('期末', 'danger'),
  MOCK: item('模拟', 'info'),
  OTHER: item('其他', 'info')
}

export const EXAM_STATUS = {
  ENTRY: item('录入中', 'warning'),
  PUBLISHED: item('已发布', 'success'),
  ARCHIVED: item('已归档', 'info')
}

export const HOMEWORK_TYPE = {
  DAILY: item('日常作业', 'primary'),
  WEEKEND: item('周末作业', 'success'),
  HOLIDAY: item('假期作业', 'warning'),
  PRACTICE: item('实践作业', 'danger')
}

export const HOMEWORK_STATUS = {
  PUBLISHED: item('进行中', 'success'),
  CLOSED: item('已截止（可补交）', 'warning'),
  FINISHED: item('已结束', 'info')
}

export const MY_HOMEWORK_STATUS = {
  NOT_SUBMITTED: item('未提交', 'warning'),
  OVERDUE: item('已逾期待补交', 'danger'),
  SUBMITTED: item('已提交', 'primary'),
  LATE: item('迟交', 'warning'),
  REVIEWED: item('已批改', 'success'),
  ABSENT: item('未提交', 'info')
}

export const REVIEW_STATUS = {
  SUBMITTED: item('待批改', 'warning'),
  REVIEWED: item('已批改', 'success'),
  ABSENT: item('未提交', 'info')
}

export const GRADE_LEVEL = {
  A: item('优', 'success'),
  B: item('良', 'primary'),
  C: item('中', 'warning'),
  D: item('待改进', 'danger')
}

export const LEAVE_TYPE = {
  SICK: item('病假', 'danger'),
  PERSONAL: item('事假', 'primary'),
  OTHER: item('其他', 'info')
}

export const LEAVE_STATUS = {
  PENDING_TEACHER: item('待班主任审批', 'warning'),
  PENDING_SCHOOL: item('待学校审批', 'warning'),
  APPROVED: item('已通过', 'success'),
  REJECTED: item('已驳回', 'danger'),
  WITHDRAWN: item('已撤回', 'info')
}

export const LEAVE_ACTION = {
  SUBMIT: item('提交申请', 'primary'),
  APPROVE: item('审批同意', 'success'),
  REJECT: item('审批驳回', 'danger'),
  WITHDRAW: item('撤回申请', 'info')
}

export const GROWTH_CATEGORY = {
  MORAL: item('思想品德', 'primary'),
  ACADEMIC: item('学业水平', 'success'),
  HEALTH: item('身心健康', 'warning'),
  ART: item('艺术素养', 'danger'),
  PRACTICE: item('社会实践', 'info'),
  HONOR: item('获奖荣誉', 'danger')
}

export const COMMENT_STATUS = {
  DRAFT: item('草稿', 'info'),
  PUBLISHED: item('已发布', 'success')
}

export const MSG_CATEGORY = {
  CONSULT: item('学业咨询', 'primary'),
  SUGGEST: item('建议意见', 'warning'),
  HELP: item('求助', 'danger'),
  THANKS: item('感谢', 'success'),
  OTHER: item('其他', 'info')
}

export const MSG_STATUS = {
  OPEN: item('待回复', 'warning'),
  REPLIED: item('已回复', 'success'),
  CLOSED: item('已关闭', 'info')
}

export const NOTIF_TYPE = {
  NOTICE: item('通知', 'primary'),
  HOMEWORK: item('作业', 'success'),
  LEAVE: item('请假', 'warning'),
  MESSAGE: item('留言', 'danger'),
  SCORE: item('成绩', 'primary'),
  SYSTEM: item('系统', 'info')
}

/** 把字典转成下拉框选项 [{ value, label }] */
export const toOptions = (dict) =>
  Object.entries(dict).map(([value, v]) => ({ value, label: v.label }))
