/** 取姓名的首字 / 末字作为文字头像 */
export function initials(name) {
  if (!name) return '?'
  return name.length <= 2 ? name.slice(-1) : name.slice(-2)
}

/** 根据字符串生成稳定的头像背景色 */
const COLORS = ['#3a6ff8', '#22a06b', '#e6a23c', '#f56c6c', '#8e6bf0', '#13c2c2', '#eb2f96', '#722ed1']
export function avatarColor(name = '') {
  let sum = 0
  for (const ch of name) sum += ch.charCodeAt(0)
  return COLORS[sum % COLORS.length]
}

/** 数字格式化：保留一位小数并去掉多余的 0 */
export function num(value, digits = 1) {
  if (value === null || value === undefined || value === '') return '-'
  const n = Number(value)
  if (Number.isNaN(n)) return '-'
  return String(parseFloat(n.toFixed(digits)))
}

/** 百分比进度条颜色 */
export function rateColor(rate) {
  if (rate >= 85) return 'success'
  if (rate >= 60) return 'primary'
  if (rate >= 50) return 'warning'
  return 'danger'
}

/** 得分差值文字（正数加 +） */
export function diffText(diff) {
  if (diff === null || diff === undefined) return '-'
  const n = Number(diff)
  return n > 0 ? `+${num(n)}` : num(n)
}

/** 通知发布范围文字 */
export function scopeText(row) {
  if (!row) return ''
  if (row.scopeType === 'ALL') return '全校'
  if (row.scopeType === 'GRADE') return row.targetGrade || '年级'
  return row.targetClassName || '班级'
}

/** 问候语 */
export function greeting() {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 9) return '早上好'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
}

/** 文件大小 */
export function fileSize(size) {
  if (!size) return ''
  if (size < 1024) return `${size}B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)}KB`
  return `${(size / 1024 / 1024).toFixed(1)}MB`
}

/** 根据扩展名返回附件图标 */
export function fileIcon(name = '') {
  const ext = name.split('.').pop().toLowerCase()
  if (['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp'].includes(ext)) return 'Picture'
  if (ext === 'pdf') return 'Document'
  if (['doc', 'docx'].includes(ext)) return 'Document'
  if (['xls', 'xlsx'].includes(ext)) return 'Grid'
  if (['ppt', 'pptx'].includes(ext)) return 'DataBoard'
  if (['mp3', 'wav', 'm4a', 'mp4'].includes(ext)) return 'VideoPlay'
  if (['zip', 'rar', '7z'].includes(ext)) return 'Files'
  return 'Document'
}
