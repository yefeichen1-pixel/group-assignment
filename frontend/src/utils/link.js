/**
 * 把后端推送的站内消息链接转换为前端实际路由。
 * 后端链接形如 /parent/homework/3，前端对应页面为 /parent/homework?id=3（打开对应详情）。
 */
export function resolveLink(link) {
  if (!link) return '/notifications'
  let m
  if ((m = link.match(/^\/(student|parent)\/homework\/(\d+)$/))) return `/${m[1]}/homework?id=${m[2]}`
  if ((m = link.match(/^\/(student|parent)\/leave\/(\d+)$/))) return `/${m[1]}/leave?id=${m[2]}`
  if ((m = link.match(/^\/(admin|teacher)\/leave\/(\d+)$/))) return `/${m[1]}/leave?id=${m[2]}`
  if ((m = link.match(/^\/teacher\/homework\/(\d+)$/))) return `/teacher/homework?focus=${m[1]}`
  if ((m = link.match(/^\/(teacher|parent)\/message\/(\d+)$/))) return `/${m[1]}/message?id=${m[2]}`
  if ((m = link.match(/^\/(student|parent)\/score\/(\d+)$/))) return `/${m[1]}/score?examId=${m[2]}`
  return link
}
