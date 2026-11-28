<template>
  <div class="error-page">
    <div class="code">{{ code }}</div>
    <div class="title">{{ title }}</div>
    <div class="message">{{ message }}</div>
    <el-button type="primary" @click="goHome">返回首页</el-button>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useUserStore, homeOf } from '@/stores/user'

defineProps({
  code: { type: Number, default: 404 },
  title: { type: String, default: '页面不存在' },
  message: { type: String, default: '' }
})

const router = useRouter()
const store = useUserStore()

function goHome() {
  if (store.token) router.replace(homeOf(store.role))
  else router.replace('/login')
}
</script>

<style scoped>
.error-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  background: var(--hsp-page-bg);
}
.code {
  font-size: 96px;
  font-weight: 800;
  color: var(--el-color-primary);
  line-height: 1;
}
.title {
  font-size: 22px;
  font-weight: 600;
}
.message {
  color: var(--hsp-text-sub);
  margin-bottom: 12px;
}
</style>
