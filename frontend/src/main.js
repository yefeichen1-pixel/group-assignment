import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import { icons } from './icons'
import './styles/index.css'

const app = createApp(App)

// 全局注册项目用到的 Element Plus 图标，模板中可直接使用 <el-icon><Bell /></el-icon>
for (const icon of icons) {
  app.component(icon.name, icon)
}

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')
