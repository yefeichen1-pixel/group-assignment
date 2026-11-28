<template>
  <div class="page" v-loading="loading">
    <el-button text icon="Back" @click="goBack">返回列表</el-button>

    <div v-if="notice" class="card detail">
      <div class="headline">
        <el-tag v-if="notice.isTop === 1" type="danger" effect="dark" size="small">置顶</el-tag>
        <DictTag :dict="NOTICE_TYPE" :value="notice.noticeType" />
        <DictTag v-if="canPublish" :dict="NOTICE_STATUS" :value="notice.status" />
      </div>
      <h1 class="title">{{ notice.title }}</h1>
      <div class="meta">
        发布人：{{ notice.publisherName }}
        <span class="sep">|</span>
        发布时间：{{ notice.publishTime }}
        <span class="sep">|</span>
        发布范围：{{ scopeText(notice) }}
      </div>
      <el-divider />
      <div class="content pre-wrap">{{ notice.content }}</div>
      <div v-if="notice.attachments && notice.attachments.length" class="attachments">
        <div class="label">附件下载（{{ notice.attachments.length }}）</div>
        <AttachmentList :files="notice.attachments" />
      </div>
    </div>

    <!-- 发布者视角：阅读情况 -->
    <div v-if="notice && isOwner" class="card">
      <div class="card-title">
        阅读情况
        <el-button type="primary" plain size="small" icon="Bell" :loading="reminding" @click="remind">催阅未读人员</el-button>
      </div>
      <div class="read-summary">
        <el-progress :percentage="stats.readRate || 0" :stroke-width="14" :status="(stats.readRate || 0) >= 80 ? 'success' : ''" />
        <div class="read-text">
          应读 <b>{{ stats.recipientCount }}</b> 人，已读 <b class="text-success">{{ stats.readCount }}</b> 人，未读
          <b class="text-danger">{{ (stats.unreadUsers || []).length }}</b> 人
        </div>
      </div>
      <el-table v-if="(stats.unreadUsers || []).length" :data="stats.unreadUsers" size="small" max-height="260">
        <el-table-column label="姓名" prop="realName" width="120" />
        <el-table-column label="角色" width="100">
          <template #default="{ row }"><DictTag :dict="ROLE" :value="row.role" /></template>
        </el-table-column>
        <el-table-column label="班级" prop="className" min-width="120" />
        <el-table-column label="关联学生" prop="studentName" min-width="120" />
      </el-table>
      <div v-else class="text-sub" style="margin-top: 10px">所有接收人均已阅读</div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { noticeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { NOTICE_TYPE, NOTICE_STATUS, ROLE } from '@/utils/dict'
import { scopeText } from '@/utils/format'
import DictTag from '@/components/DictTag.vue'
import AttachmentList from '@/components/AttachmentList.vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const loading = ref(false)
const reminding = ref(false)
const notice = ref(null)
const stats = ref({})

// 发布者/管理员访问时后端会返回阅读统计
const isOwner = computed(() => notice.value && notice.value.readCount !== null && notice.value.readCount !== undefined)
const canPublish = computed(() => store.isAdmin || store.isTeacher)

onMounted(async () => {
  loading.value = true
  try {
    notice.value = await noticeApi.detail(route.params.id)
    if (isOwner.value) stats.value = await noticeApi.readStats(notice.value.id)
    // 阅读后未读数变化
    store.fetchBadges()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    loading.value = false
  }
})

async function remind() {
  reminding.value = true
  try {
    const count = await noticeApi.remind(notice.value.id)
    ElMessage.success(`已提醒 ${count} 位未读人员`)
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    reminding.value = false
  }
}

function goBack() {
  if (window.history.length > 1) router.back()
  else router.push(`/${store.rolePath}/notice`)
}
</script>

<style scoped>
.detail {
  padding: 26px 32px;
}
.headline {
  display: flex;
  gap: 8px;
  align-items: center;
}
.title {
  font-size: 24px;
  margin: 12px 0 8px;
  line-height: 1.4;
}
.meta {
  color: var(--hsp-text-sub);
  font-size: 13px;
}
.sep {
  margin: 0 8px;
}
.content {
  font-size: 15px;
}
.attachments {
  margin-top: 20px;
}
.label {
  font-size: 13px;
  color: var(--hsp-text-sub);
  margin-bottom: 8px;
}
.read-summary {
  display: flex;
  align-items: center;
  gap: 20px;
}
.read-summary :deep(.el-progress) {
  flex: 1;
}
.read-text b {
  font-size: 16px;
  margin: 0 2px;
}
</style>
