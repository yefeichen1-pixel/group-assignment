import axios from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'hsp_token'
export const LOGIN_MESSAGE_KEY = 'hsp_login_message'
/** 登录失效事件：由 App.vue 监听并在应用内跳转登录页（避免整页刷新丢失提示） */
export const UNAUTHORIZED_EVENT = 'hsp:unauthorized'

/**
 * Axios 实例：统一携带 token、统一处理业务码（401 跳登录、403 无权限、其他错误弹出提示）。
 * 后端约定：HTTP 状态码始终为 200，业务结果看 body.code（200 成功）。
 */
const service = axios.create({
  // 开发环境走 Vite 代理，生产环境由 Nginx / Spring Boot 提供 /api
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 30000
})

service.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

/**
 * 登录失效：清除本地 token 并广播事件。
 * 不在这里直接引入 router / store（避免循环依赖），也不做整页跳转，
 * 由 App.vue 统一在应用内切换到登录页并展示“登录已过期”的提示。
 */
function handleUnauthorized(message) {
  const hadToken = !!localStorage.getItem(TOKEN_KEY)
  localStorage.removeItem(TOKEN_KEY)
  sessionStorage.setItem(LOGIN_MESSAGE_KEY, message || '登录已过期，请重新登录')
  if (hadToken) {
    window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT, { detail: message }))
  }
}

service.interceptors.response.use(
  (response) => {
    // 文件流（导出 Excel）直接返回
    if (response.data instanceof Blob) {
      return response.data
    }
    const res = response.data
    if (res.code === 200) {
      return res.data
    }
    if (res.code === 401) {
      handleUnauthorized(res.message)
      return Promise.reject(new Error(res.message || '未登录'))
    }
    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  (error) => {
    if (error.name === 'CanceledError' || error.name === 'AbortError') {
      return Promise.reject(error)
    }
    ElMessage.error('网络异常或服务器未启动，请稍后重试')
    return Promise.reject(error)
  }
)

export const get = (url, params, config = {}) => service.get(url, { params, ...config })
export const post = (url, data, config = {}) => service.post(url, data, config)
export const put = (url, data, config = {}) => service.put(url, data, config)
export const del = (url, params) => service.delete(url, { params })

/** 上传文件（multipart/form-data），可附带 query 参数 */
export function upload(url, file, fieldName = 'file', params) {
  const form = new FormData()
  form.append(fieldName, file)
  return service.post(url, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
    params
  })
}

/** 下载文件（导出 Excel 等）：blob 流保存为指定文件名 */
export async function download(url, params, fileName = '导出文件.xlsx') {
  const blob = await service.get(url, { params, responseType: 'blob' })
  // 出错时后端返回 JSON，需还原提示信息
  if (blob.type === 'application/json') {
    const json = JSON.parse(await blob.text())
    ElMessage.error(json.message || '导出失败')
    throw new Error(json.message || '导出失败')
  }
  const link = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = link
  a.download = fileName
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(link)
}

export default service
