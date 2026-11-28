// Generates src/icons.js: registers only the Element Plus icons actually used in the project.
import fs from 'node:fs'
import path from 'node:path'

const root = path.resolve('src')
const icons = (await import('@element-plus/icons-vue')).default || (await import('@element-plus/icons-vue'))
const iconNames = new Set(Object.keys(icons))

const files = []
const walk = (dir) => {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name)
    if (e.isDirectory()) walk(p)
    else if (/\.(vue|js)$/.test(e.name)) files.push(p)
  }
}
walk(root)

const used = new Set()
for (const f of files) {
  const t = fs.readFileSync(f, 'utf8')
  for (const m of t.matchAll(/\bicon=["']([A-Z][A-Za-z0-9]+)["']/g)) used.add(m[1])
  for (const m of t.matchAll(/\bicon:\s*['"]([A-Z][A-Za-z0-9]+)['"]/g)) used.add(m[1])
  // <el-icon> 块内的所有图标标签（一个 el-icon 内可能有 v-if / v-else 多个候选图标）
  for (const block of t.matchAll(/<el-icon[^>]*>([\s\S]*?)<\/el-icon>/g)) {
    for (const m of block[1].matchAll(/<([A-Z][A-Za-z0-9]+)(?:\s[^>]*)?\/>/g)) used.add(m[1])
  }
  for (const m of t.matchAll(/<component :is="([A-Z][A-Za-z0-9]+)"(?:\s[^>]*)?\/>/g)) used.add(m[1])
  for (const m of t.matchAll(/:prefix-icon="([A-Z][A-Za-z0-9]+)"/g)) used.add(m[1])
}
// utils/format.js 的 fileIcon() 以返回值形式给出图标名，扫描不到，这里手工补充
for (const n of ['Picture', 'Document', 'Grid', 'DataBoard', 'VideoPlay', 'Files']) used.add(n)
const missing = [...used].filter((n) => n !== 'Component' && !iconNames.has(n))
const names = [...used].filter((n) => n !== 'Component' && iconNames.has(n)).sort()
if (missing.length) console.error('NOT IN ICON SET:', missing.join(', '))

// 图标包只有具名导出，这里合并为一条 import 语句
const CHARS_PER_LINE = 100
const lines = []
let line = 'import {'
for (const n of names) {
  const piece = ` ${n},`
  if (line.length + piece.length > CHARS_PER_LINE) {
    lines.push(line)
    line = '  '
  }
  line += piece
}
lines.push(line + ' } from \'@element-plus/icons-vue\'')

const content = `/**
 * 按需注册本项目实际用到的 Element Plus 图标（共 ${names.length} 个），
 * 避免把全部 290 多个图标都打进首屏包。模板中可直接使用 <el-icon><Bell /></el-icon>，
 * 菜单、统计卡片等通过名称动态使用的图标同样需要在此注册。
 * 本文件由 scripts/gen-icons.mjs 扫描源码生成；新增图标后重新执行
 *   node scripts/gen-icons.mjs
 * 即可（或在 fileIcon() 等以返回值给出图标名的地方，到生成脚本的手工补充列表中登记）。
 */
${lines.join('\n')}

export const icons = [
  ${names.map((n) => `  ${n},`).join('\n')}
]
`
fs.writeFileSync(path.join(root, 'icons.js'), content, 'utf8')
console.log(`icons.js generated with ${names.length} icons; unused icons skipped: ${iconNames.size - names.length}`)
