<template>
  <div class="page">
    <PageHeader title="通知中心" :description="unread ? `您有 ${unread} 条未读通知` : '通知已全部阅读'">
      <el-button v-if="canPublish" type="primary" icon="EditPen" @click="$router.push(`/${rp}/notice-manage`)">发布通知</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.noticeType" @change="search">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button v-for="(v, k) in NOTICE_TYPE" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
        <el-input v-model="query.keyword" placeholder="搜索通知标题" clearable style="width: 240px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button icon="Refresh" circle @click="load" />
      </div>

      <el-table :data="list" :empty-text="'暂无通知'" v-loading="loading" class="clickable-rows" @row-click="open">
        <el-table-column label="标题" min-width="320">
          <template #default="{ row }">
            <el-tag v-if="row.isTop === 1" type="danger" size="small" effect="dark" class="mr-8">置顶</el-tag>
            <span :class="['title', { read: row.read }]">{{ row.title }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }"><DictTag :dict="NOTICE_TYPE" :value="row.noticeType" /></template>
        </el-table-column>
        <el-table-column label="发布人" prop="publisherName" width="100" />
        <el-table-column label="发布范围" width="110">
          <template #default="{ row }">{{ scopeText(row) }}</template>
        </el-table-column>
        <el-table-column label="发布时间" prop="publishTime" width="160" />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.read ? 'info' : 'danger'" size="small" effect="plain">{{ row.read ? '已读' : '未读' }}</el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { noticeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { NOTICE_TYPE } from '@/utils/dict'
import { scopeText } from '@/utils/format'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const rp = computed(() => store.rolePath)
const canPublish = computed(() => store.isAdmin || store.isTeacher)
const unread = computed(() => store.badges.notices)

const { list, total, loading, query, load, search } = usePaging(
  (q) => noticeApi.inbox({ page: q.page, size: q.size, keyword: q.keyword || undefined, noticeType: q.noticeType || undefined }),
  { keyword: '', noticeType: '' }
)

onMounted(async () => {
  await load()
  // 从消息中心跳转而来：直接打开对应通知
  if (route.query.id) open({ id: route.query.id })
})

function open(row) {
  router.push(`/${rp.value}/notice/${row.id}`)
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  margin-bottom: 12px;
}
.title {
  font-weight: 700;
  cursor: pointer;
}
.title:hover {
  color: var(--el-color-primary);
}
.title.read {
  font-weight: normal;
  color: var(--hsp-text-main);
}
.mr-8 {
  margin-right: 8px;
}
:deep(.clickable-rows .el-table__row) {
  cursor: pointer;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
