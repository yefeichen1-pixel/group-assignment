<template>
  <div class="sidebar-inner">
    <div class="logo" @click="goHome">
      <img src="/favicon.svg" alt="logo" />
      <transition name="fade">
        <span v-if="!collapsed" class="logo-text">家校协同智慧互通平台</span>
      </transition>
    </div>
    <el-scrollbar class="menu-scroll">
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="menu"
      >
        <template v-for="item in menus" :key="item.key">
          <el-sub-menu v-if="item.children" :index="item.key">
            <template #title>
              <el-icon><component :is="item.icon" /></el-icon>
              <span>{{ item.title }}</span>
            </template>
            <el-menu-item v-for="child in item.children" :key="child.key" :index="child.path" @click="$emit('navigate')">
              <el-icon><component :is="child.icon" /></el-icon>
              <template #title>
                <span>{{ child.title }}</span>
                <el-badge v-if="badgeOf(child)" :value="badgeOf(child)" :max="99" class="menu-badge" />
              </template>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="item.path" @click="$emit('navigate')">
            <el-icon><component :is="item.icon" /></el-icon>
            <template #title>
              <span>{{ item.title }}</span>
              <el-badge v-if="badgeOf(item)" :value="badgeOf(item)" :max="99" class="menu-badge" />
            </template>
          </el-menu-item>
        </template>
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore, homeOf } from '@/stores/user'
import { MENUS } from '@/router/menus'

defineProps({
  collapsed: { type: Boolean, default: false }
})
defineEmits(['navigate'])

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const menus = computed(() => MENUS[store.role] || [])

/** 详情页（如 /parent/notice/12）高亮所属菜单（/parent/notice） */
const activeMenu = computed(() => {
  const parts = route.path.split('/').filter(Boolean)
  return parts.length > 2 ? '/' + parts.slice(0, 2).join('/') : route.path
})

function badgeOf(item) {
  return item.badge ? store.badges[item.badge] || 0 : 0
}

function goHome() {
  router.push(homeOf(store.role))
}
</script>

<style scoped>
.sidebar-inner {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: var(--hsp-sidebar-bg);
}
.logo {
  height: var(--hsp-header-h);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  cursor: pointer;
  overflow: hidden;
  flex-shrink: 0;
}
.logo img {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
}
.logo-text {
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  white-space: nowrap;
}
.menu-scroll {
  flex: 1;
}
.menu {
  border-right: none;
  background: transparent;
  --el-menu-text-color: #aebacd;
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.06);
  --el-menu-active-color: #fff;
  --el-menu-item-height: 46px;
  --el-menu-sub-item-height: 42px;
}
.menu:not(.el-menu--collapse) {
  width: 100%;
}
:deep(.el-menu-item.is-active) {
  background: var(--hsp-sidebar-active) !important;
  color: #fff;
  border-radius: 8px;
  margin: 0 8px;
  width: calc(100% - 16px);
}
:deep(.el-menu--collapse .el-menu-item.is-active) {
  margin: 0 6px;
  width: calc(100% - 12px);
}
:deep(.el-sub-menu__title:hover),
:deep(.el-menu-item:hover) {
  color: #fff;
}
:deep(.el-menu--collapse) {
  width: 64px;
}
.menu-badge {
  margin-left: 8px;
}
:deep(.menu-badge .el-badge__content) {
  position: static;
  transform: none;
}
</style>
