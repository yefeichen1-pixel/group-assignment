<template>
  <router-view />
</template>

<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { UNAUTHORIZED_EVENT, LOGIN_MESSAGE_KEY } from '@/api/request'

const router = useRouter()
const route = useRoute()
const store = useUserStore()

/**
 * 监听登录失效事件（任意接口返回 401 时由请求拦截器发出）：
 * 清空登录状态并在应用内跳转到登录页，同时保留“登录已过期”的提示与原页面地址。
 */
function onUnauthorized(event) {
  store.logout()
  sessionStorage.setItem(LOGIN_MESSAGE_KEY, event.detail || '登录已过期，请重新登录')
  if (route.path !== '/login') {
    router.replace({ path: '/login', query: { redirect: route.fullPath } })
  }
}

onMounted(() => {
  window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
})

onBeforeUnmount(() => {
  window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
})
</script>
