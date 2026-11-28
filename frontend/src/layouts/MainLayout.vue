<template>
  <el-container class="layout">
    <!-- 桌面端侧边栏 -->
    <el-aside v-if="!isMobile" :width="collapsed ? '64px' : '224px'" class="sidebar">
      <SidebarMenu :collapsed="collapsed" />
    </el-aside>

    <el-container class="body">
      <el-header class="header" height="60px">
        <div class="header-left">
          <el-button text circle class="icon-btn" @click="toggleMenu">
            <el-icon :size="18">
              <Fold v-if="!collapsed && !isMobile" />
              <Expand v-else-if="!isMobile" />
              <Menu v-else />
            </el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="homePath">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="route.path !== homePath">{{ route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <!-- 站内消息 -->
          <el-popover placement="bottom-end" :width="360" trigger="click" @show="loadLatest">
            <template #reference>
              <el-badge :value="store.badges.notifications" :hidden="!store.badges.notifications" :max="99" class="header-badge">
                <el-button text circle class="icon-btn" title="消息中心">
                  <el-icon :size="20"><Bell /></el-icon>
                </el-button>
              </el-badge>
            </template>
            <div class="pop-title">最新消息</div>
            <div v-if="latest.length === 0" class="pop-empty">暂无消息</div>
            <div v-for="n in latest" :key="n.id" class="pop-item" :class="{ unread: !n.isRead }" @click="goNotification(n)">
              <div class="pop-icon" :class="'t-' + n.notifType.toLowerCase()">
                {{ (NOTIF_TYPE[n.notifType] || {}).label?.slice(0, 1) }}
              </div>
              <div class="pop-body">
                <div class="pop-text ellipsis">{{ n.title }}</div>
                <div class="pop-time">{{ n.createdTime }}</div>
              </div>
            </div>
            <div class="pop-footer" @click="router.push('/notifications')">查看全部消息</div>
          </el-popover>

          <!-- 当前学期 -->
          <span class="term-chip hide-on-mobile">{{ currentTerm }}</span>

          <!-- 用户菜单 -->
          <el-dropdown trigger="click" @command="onCommand">
            <div class="user">
              <span class="avatar-name" :style="{ background: avatarColor(store.displayName) }">{{ initials(store.displayName) }}</span>
              <span class="user-info hide-on-mobile">
                <span class="user-name">{{ store.displayName }}</span>
                <span class="user-role">{{ store.roleLabel }}</span>
              </span>
              <el-icon class="hide-on-mobile"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile" icon="User">个人中心</el-dropdown-item>
                <el-dropdown-item command="password" icon="Key">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" icon="SwitchButton" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>

    <!-- 移动端：侧边栏改为抽屉 -->
    <el-drawer
      v-if="isMobile"
      v-model="mobileMenuVisible"
      direction="ltr"
      size="220px"
      :with-header="false"
      class="sidebar-drawer"
    >
      <SidebarMenu @navigate="mobileMenuVisible = false" />
    </el-drawer>

    <PasswordDialog v-model="passwordVisible" />
  </el-container>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore, homeOf } from '@/stores/user'
import { commonApi, notificationApi } from '@/api'
import { initials, avatarColor } from '@/utils/format'
import { NOTIF_TYPE } from '@/utils/dict'
import SidebarMenu from './SidebarMenu.vue'
import PasswordDialog from '@/components/PasswordDialog.vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const collapsed = ref(false)
const mobileMenuVisible = ref(false)
const passwordVisible = ref(false)
const isMobile = ref(window.innerWidth < 768)
const currentTerm = ref('')
const latest = ref([])

const homePath = computed(() => homeOf(store.role))

function toggleMenu() {
  if (isMobile.value) {
    mobileMenuVisible.value = !mobileMenuVisible.value
  } else {
    collapsed.value = !collapsed.value
  }
}

function onResize() {
  isMobile.value = window.innerWidth < 768
}

let timer = null
async function refreshBadges() {
  await store.fetchBadges()
}

async function loadLatest() {
  try {
    const data = await notificationApi.page({ page: 1, size: 8 })
    latest.value = data.list || []
  } catch (e) {
    latest.value = []
  }
}

async function goNotification(n) {
  try {
    await notificationApi.read(n.id)
  } catch (e) {
    // 忽略
  }
  refreshBadges()
  router.push(n.link || '/notifications')
}

function onCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'password') {
    passwordVisible.value = true
  } else if (command === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning'
    })
      .then(() => {
        store.logout()
        ElMessage.success('已安全退出')
        router.replace('/login')
      })
      .catch(() => {})
  }
}

onMounted(async () => {
  window.addEventListener('resize', onResize)
  refreshBadges()
  timer = setInterval(refreshBadges, 30000)
  try {
    const term = await commonApi.currentTerm()
    currentTerm.value = term.termName
  } catch (e) {
    currentTerm.value = ''
  }
})

// 切换页面时刷新角标（页面操作后未读数会变化）
watch(() => route.fullPath, refreshBadges)

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.layout {
  height: 100%;
}

.sidebar {
  background: var(--hsp-sidebar-bg);
  transition: width 0.2s;
  overflow: hidden;
}

.body {
  flex-direction: column;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #eef1f6;
  padding: 0 16px 0 8px;
  position: sticky;
  top: 0;
  z-index: 10;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.icon-btn {
  color: var(--hsp-text-main);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.term-chip {
  font-size: 12px;
  color: var(--hsp-text-sub);
  background: #f4f6fb;
  padding: 4px 10px;
  border-radius: 12px;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 8px;
}
.user:hover {
  background: #f4f6fb;
}

.user-info {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}
.user-name {
  font-size: 14px;
  font-weight: 600;
}
.user-role {
  font-size: 12px;
  color: var(--hsp-text-sub);
}

.main {
  background: var(--hsp-page-bg);
  padding: 0;
  overflow-y: auto;
}

/* 消息弹层 */
.pop-title {
  font-weight: 600;
  padding: 4px 0 10px;
  border-bottom: 1px solid #eef1f6;
}
.pop-empty {
  text-align: center;
  color: var(--hsp-text-sub);
  padding: 30px 0;
}
.pop-item {
  display: flex;
  gap: 10px;
  padding: 10px 4px;
  border-bottom: 1px solid #f4f6fb;
  cursor: pointer;
  align-items: center;
}
.pop-item:hover {
  background: #f9faff;
}
.pop-item.unread .pop-text {
  font-weight: 600;
}
.pop-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
  flex-shrink: 0;
  background: #eff4ff;
  color: #3a6ff8;
}
.pop-icon.t-homework { background: #e8f8f0; color: #22a06b; }
.pop-icon.t-leave { background: #fdf4e7; color: #e6a23c; }
.pop-icon.t-message { background: #fdecec; color: #f56c6c; }
.pop-icon.t-system { background: #f1f3f7; color: #6b7a90; }
.pop-body {
  min-width: 0;
  flex: 1;
}
.pop-time {
  font-size: 12px;
  color: var(--hsp-text-sub);
  margin-top: 2px;
}
.pop-footer {
  text-align: center;
  color: var(--el-color-primary);
  padding-top: 10px;
  cursor: pointer;
  font-size: 13px;
}
</style>
