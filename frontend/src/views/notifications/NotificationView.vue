<template>
  <div class="page">
    <PageHeader title="消息中心" :description="`未读 ${unread} 条消息`">
      <el-button icon="Check" :disabled="!unread" @click="readAll">全部标为已读</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.unreadOnly" @change="search">
          <el-radio-button :value="false">全部</el-radio-button>
          <el-radio-button :value="true">仅看未读</el-radio-button>
        </el-radio-group>
        <el-select v-model="query.notifType" placeholder="消息类型" clearable style="width: 140px" @change="search">
          <el-option v-for="(v, k) in NOTIF_TYPE" :key="k" :value="k" :label="v.label" />
        </el-select>
      </div>

      <div v-loading="loading" class="list">
        <div v-for="n in list" :key="n.id" class="item" :class="{ unread: !n.isRead }" @click="open(n)">
          <div class="icon" :class="'t-' + n.notifType.toLowerCase()">
            {{ (NOTIF_TYPE[n.notifType] || {}).label?.slice(0, 1) }}
          </div>
          <div class="body">
            <div class="row1">
              <span class="title ellipsis">{{ n.title }}</span>
              <el-tag :type="(NOTIF_TYPE[n.notifType] || {}).type" size="small" effect="plain">{{ (NOTIF_TYPE[n.notifType] || {}).label || n.notifType }}</el-tag>
            </div>
            <div class="content ellipsis">{{ n.content }}</div>
          </div>
          <span class="time">{{ n.createdTime }}</span>
          <el-icon class="remove" title="删除" @click.stop="remove(n)"><Delete /></el-icon>
        </div>
        <el-empty v-if="!loading && !list.length" description="暂无消息" />
      </div>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { notificationApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { NOTIF_TYPE } from '@/utils/dict'
import { resolveLink } from '@/utils/link'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'

const router = useRouter()
const store = useUserStore()

const { list, total, loading, query, load, search } = usePaging(
  (q) => notificationApi.page({ page: q.page, size: q.size, unreadOnly: q.unreadOnly || undefined, notifType: q.notifType || undefined }),
  { unreadOnly: false, notifType: '' }
)

const unread = computed(() => store.badges.notifications)

onMounted(load)

async function open(n) {
  if (!n.isRead) {
    try {
      await notificationApi.read(n.id)
    } catch (e) {
      // 忽略
    }
    n.isRead = 1
    store.fetchBadges()
  }
  router.push(resolveLink(n.link))
}

async function readAll() {
  await notificationApi.readAll()
  ElMessage.success('已全部标记为已读')
  store.fetchBadges()
  load()
}

function remove(n) {
  ElMessageBox.confirm('确定删除这条消息吗？', '提示', { type: 'warning' })
    .then(async () => {
      await notificationApi.remove(n.id)
      ElMessage.success('已删除')
      load()
    })
    .catch(() => {})
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 8px;
  border-bottom: 1px solid #f4f6fb;
  cursor: pointer;
}
.item:hover {
  background: #f9faff;
}
.icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 700;
  flex-shrink: 0;
  background: #eff4ff;
  color: #3a6ff8;
}
.icon.t-homework { background: #e8f8f0; color: #22a06b; }
.icon.t-leave { background: #fdf4e7; color: #e6a23c; }
.icon.t-message { background: #fdecec; color: #f56c6c; }
.icon.t-system { background: #f1f3f7; color: #6b7a90; }
.body {
  flex: 1;
  min-width: 0;
}
.row1 {
  display: flex;
  align-items: center;
  gap: 8px;
}
.item.unread .title::before {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-color-danger);
  margin-right: 6px;
  vertical-align: middle;
}
.title {
  font-weight: 600;
}
.item.unread .title {
  font-weight: 700;
}
.content {
  color: var(--hsp-text-sub);
  font-size: 13px;
  margin-top: 4px;
}
.time {
  color: var(--hsp-text-sub);
  font-size: 12px;
  white-space: nowrap;
}
.remove {
  color: #c9d1de;
  opacity: 0;
}
.item:hover .remove {
  opacity: 1;
}
.remove:hover {
  color: var(--el-color-danger);
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
