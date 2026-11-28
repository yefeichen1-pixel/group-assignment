<template>
  <div class="page">
    <PageHeader :title="store.isParent ? '作业情况' : '我的作业'" :description="store.isParent ? `了解${store.childName}的作业与完成情况，未完成时可发起督促` : '按时完成老师布置的作业'">
      <el-button icon="Refresh" circle @click="load" />
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.status" @change="search">
          <el-radio-button v-for="(v, k) in tabs" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
        <el-input v-model="query.keyword" placeholder="搜索作业标题" clearable style="width: 220px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>

      <el-table :data="list" v-loading="loading" class="clickable-rows" @row-click="openDetail">
        <el-table-column label="作业" min-width="280">
          <template #default="{ row }">
            <div class="hw-title ellipsis">{{ row.title }}</div>
            <div class="hw-sub">
              <DictTag :dict="HOMEWORK_TYPE" :value="row.homeworkType" />
              <span>{{ row.subjectName }} · {{ row.teacherName }}</span>
              <el-tag v-if="row.requireUpload" size="small" type="info" effect="plain">需上传附件</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="截止时间" width="170">
          <template #default="{ row }">
            <div :class="{ 'text-danger': row.myStatus === 'OVERDUE' }">{{ row.dueTime }}</div>
            <DictTag :dict="HOMEWORK_STATUS" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="我的状态" width="120" align="center">
          <template #default="{ row }"><DictTag :dict="MY_HOMEWORK_STATUS" :value="row.myStatus" /></template>
        </el-table-column>
        <el-table-column label="评定 / 评语" min-width="200">
          <template #default="{ row }">
            <template v-if="row.mySubmission && row.mySubmission.reviewStatus === 'REVIEWED'">
              <DictTag :dict="GRADE_LEVEL" :value="row.mySubmission.gradeLevel" />
              <span class="comment ellipsis" :title="row.mySubmission.teacherComment">{{ row.mySubmission.teacherComment }}</span>
            </template>
            <span v-else class="text-sub">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button v-if="store.isStudent && row.canSubmit" link type="primary" icon="Upload" @click.stop="openSubmit(row)">
              {{ row.mySubmission ? '重新提交' : '提交作业' }}
            </el-button>
            <el-button v-if="store.isParent && !row.mySubmission && row.status !== 'FINISHED'" link type="warning" icon="Bell" @click.stop="urge(row)">督促完成</el-button>
            <el-button link icon="View" @click.stop="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !list.length" description="暂无作业" />

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="作业详情" size="520px">
      <template v-if="detail">
        <h3 class="d-title">{{ detail.title }}</h3>
        <div class="d-meta">
          <DictTag :dict="HOMEWORK_TYPE" :value="detail.homeworkType" />
          <span>{{ detail.subjectName }} · {{ detail.teacherName }}</span>
          <DictTag :dict="HOMEWORK_STATUS" :value="detail.status" />
        </div>
        <div class="d-block">
          <div class="d-label">作业要求</div>
          <div class="pre-wrap">{{ detail.content }}</div>
          <AttachmentList v-if="detail.attachments && detail.attachments.length" :files="detail.attachments" style="margin-top: 8px" />
        </div>
        <div class="d-block">
          <div class="d-label">截止时间：{{ detail.dueTime }}</div>
        </div>
        <el-divider />
        <div class="d-block">
          <div class="d-label">我的提交 <DictTag :dict="MY_HOMEWORK_STATUS" :value="detail.myStatus" /></div>
          <template v-if="detail.mySubmission">
            <div class="text-sub" style="margin: 6px 0">提交时间：{{ detail.mySubmission.submitTime }}<el-tag v-if="detail.mySubmission.isLate" type="warning" size="small" class="ml-8">迟交</el-tag></div>
            <div v-if="detail.mySubmission.content" class="pre-wrap">{{ detail.mySubmission.content }}</div>
            <AttachmentList v-if="detail.mySubmission.attachments && detail.mySubmission.attachments.length" :files="detail.mySubmission.attachments" style="margin-top: 8px" />
          </template>
          <div v-else class="text-sub">尚未提交</div>
        </div>
        <div class="d-block" v-if="detail.mySubmission && detail.mySubmission.reviewStatus === 'REVIEWED'">
          <div class="d-label">教师批改</div>
          <div class="review-box">
            <div>等级：<DictTag :dict="GRADE_LEVEL" :value="detail.mySubmission.gradeLevel" /></div>
            <div class="pre-wrap">评语：{{ detail.mySubmission.teacherComment || '无' }}</div>
            <div class="text-sub" style="font-size: 12px">{{ detail.mySubmission.reviewerName }} · {{ detail.mySubmission.reviewTime }}</div>
          </div>
        </div>
        <div class="d-actions">
          <el-button v-if="store.isStudent && detail.canSubmit" type="primary" icon="Upload" @click="openSubmit(detail)">{{ detail.mySubmission ? '重新提交' : '提交作业' }}</el-button>
          <el-button v-if="store.isParent && !detail.mySubmission && detail.status !== 'FINISHED'" type="warning" icon="Bell" @click="urge(detail)">督促完成</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- 提交作业 -->
    <el-dialog v-model="submitVisible" :title="submitTarget ? `提交作业：${submitTarget.title}` : '提交作业'" width="560px" destroy-on-close :close-on-click-modal="false">
      <el-alert v-if="submitTarget && submitTarget.status === 'CLOSED'" type="warning" show-icon :closable="false" title="作业已过截止时间，本次提交将记为迟交" class="mb-12" />
      <el-form label-width="80px">
        <el-form-item label="作答内容">
          <el-input v-model="submitForm.content" type="textarea" :rows="6" placeholder="请输入作答内容（如已完成情况、答案等）" />
        </el-form-item>
        <el-form-item :label="submitTarget && submitTarget.requireUpload ? '附件（必填）' : '附件'">
          <FileUpload v-model="submitForm.attachments" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="submitVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">确认提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { homeworkApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { HOMEWORK_TYPE, HOMEWORK_STATUS, MY_HOMEWORK_STATUS, GRADE_LEVEL } from '@/utils/dict'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'
import AttachmentList from '@/components/AttachmentList.vue'
import FileUpload from '@/components/FileUpload.vue'

const route = useRoute()
const store = useUserStore()

// 按作业状态筛选：进行中 / 已截止 / 已结束
const tabs = {
  '': { label: '全部' },
  PUBLISHED: { label: '进行中' },
  CLOSED: { label: '已截止' },
  FINISHED: { label: '已结束' }
}

const { list, total, loading, query, load, search } = usePaging(
  (q) => homeworkApi.page({ page: q.page, size: q.size, keyword: q.keyword || undefined, status: q.status || undefined }),
  { keyword: '', status: '' }
)

onMounted(async () => {
  await load()
  // 从消息中心跳转而来：打开指定作业
  if (route.query.id) {
    const target = list.value.find((h) => String(h.id) === String(route.query.id))
    if (target) openDetail(target)
  }
})

const detailVisible = ref(false)
const detail = ref(null)

async function openDetail(row) {
  try {
    detail.value = await homeworkApi.detail(row.id)
    detailVisible.value = true
  } catch (e) {
    // 错误提示已统一处理
  }
}

async function urge(row) {
  await homeworkApi.urge(row.id)
  ElMessage.success('已向孩子发送督促提醒')
}

const submitVisible = ref(false)
const submitting = ref(false)
const submitTarget = ref(null)
const submitForm = reactive({ content: '', attachments: [] })

function openSubmit(row) {
  submitTarget.value = row
  submitForm.content = row.mySubmission?.content || ''
  submitForm.attachments = row.mySubmission?.attachments ? [...row.mySubmission.attachments] : []
  submitVisible.value = true
  detailVisible.value = false
}

async function submit() {
  if (!submitForm.content.trim() && !submitForm.attachments.length) {
    ElMessage.warning('请填写作答内容或上传附件')
    return
  }
  submitting.value = true
  try {
    await homeworkApi.submit(submitTarget.value.id, {
      content: submitForm.content,
      attachments: submitForm.attachments
    })
    ElMessage.success('作业提交成功')
    submitVisible.value = false
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.hw-title {
  font-weight: 600;
}
.hw-sub {
  display: flex;
  gap: 8px;
  align-items: center;
  color: var(--hsp-text-sub);
  font-size: 12px;
  margin-top: 4px;
}
.comment {
  margin-left: 8px;
  color: var(--hsp-text-sub);
  max-width: 150px;
  display: inline-block;
  vertical-align: middle;
}
:deep(.clickable-rows .el-table__row) {
  cursor: pointer;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
.d-title {
  margin: 0 0 10px;
  font-size: 18px;
}
.d-meta {
  display: flex;
  gap: 10px;
  align-items: center;
  color: var(--hsp-text-sub);
  font-size: 13px;
  flex-wrap: wrap;
}
.d-block {
  margin-top: 16px;
}
.d-label {
  font-weight: 600;
  margin-bottom: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.review-box {
  background: #f0faf5;
  border: 1px solid #d7f0e4;
  border-radius: 10px;
  padding: 12px 14px;
  line-height: 1.9;
}
.d-actions {
  margin-top: 22px;
  display: flex;
  gap: 8px;
}
.ml-8 {
  margin-left: 8px;
}
</style>
