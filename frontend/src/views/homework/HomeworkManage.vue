<template>
  <div class="page">
    <PageHeader title="作业管理" description="布置作业并自动通知学生家长，跟踪提交情况并在线批改">
      <el-button type="primary" icon="Plus" @click="openEdit()">布置作业</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-select v-model="query.classId" placeholder="全部班级" clearable style="width: 150px" @change="search">
          <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
        </el-select>
        <el-select v-model="query.subjectId" placeholder="全部科目" clearable style="width: 130px" @change="search">
          <el-option v-for="s in subjects" :key="s.id" :value="s.id" :label="s.subjectName" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="search">
          <el-option v-for="(v, k) in HOMEWORK_STATUS" :key="k" :value="k" :label="v.label" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="搜索作业标题" clearable style="width: 200px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>

      <el-table :data="list" :empty-text="'暂无作业'" v-loading="loading">
        <el-table-column label="作业" min-width="280">
          <template #default="{ row }">
            <div class="hw-title ellipsis" :title="row.title">{{ row.title }}</div>
            <div class="hw-sub">
              <DictTag :dict="HOMEWORK_TYPE" :value="row.homeworkType" />
              <span>{{ row.className }} · {{ row.subjectName }} · {{ row.teacherName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="截止时间" width="170">
          <template #default="{ row }">
            <div>{{ row.dueTime }}</div>
            <DictTag :dict="HOMEWORK_STATUS" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="提交情况" width="190">
          <template #default="{ row }">
            <el-progress :percentage="submitRate(row)" :stroke-width="10" :status="submitRate(row) >= 90 ? 'success' : ''" />
            <span class="text-sub stat">已交 {{ row.submittedCount }} / {{ row.totalStudents }}<template v-if="row.lateCount">，迟交 {{ row.lateCount }}</template></span>
          </template>
        </el-table-column>
        <el-table-column label="批改" width="120" align="center">
          <template #default="{ row }">
            <el-badge v-if="row.pendingReviewCount" :value="row.pendingReviewCount" type="danger" class="badge">
              <el-tag type="warning" size="small" effect="plain">待批改</el-tag>
            </el-badge>
            <span v-else class="text-success">已全部批改</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" icon="View" @click="openSubmissions(row)">提交情况</el-button>
            <el-button link type="primary" icon="EditPen" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" icon="Delete" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>

    <!-- 布置 / 编辑作业 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑作业' : '布置作业'" width="640px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="作业标题" prop="title">
          <el-input v-model="form.title" placeholder="如：第三章函数练习" maxlength="200" show-word-limit />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="班级" prop="classId">
              <el-select v-model="form.classId" style="width: 100%" @change="onClassChange">
                <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="科目" prop="subjectId">
              <el-select v-model="form.subjectId" style="width: 100%">
                <el-option v-for="s in subjectOptions" :key="s.id" :value="s.id" :label="s.subjectName" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="作业类型" prop="homeworkType">
              <el-select v-model="form.homeworkType" style="width: 100%">
                <el-option v-for="(v, k) in HOMEWORK_TYPE" :key="k" :value="k" :label="v.label" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="截止时间" prop="dueTime">
              <el-date-picker
                v-model="form.dueTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="选择截止时间"
                style="width: 100%"
                :disabled-date="(d) => d.getTime() < Date.now() - 86400000"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="作业要求" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="6" placeholder="请输入作业内容与要求，学生和家长都能看到" />
        </el-form-item>
        <el-form-item label="参考附件">
          <FileUpload v-model="form.attachments" />
        </el-form-item>
        <el-form-item label="提交要求">
          <el-switch v-model="form.requireUpload" active-text="要求学生上传附件（如录音、照片、文档）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">发布作业</el-button>
      </template>
    </el-dialog>

    <!-- 提交情况 -->
    <el-dialog v-model="subsVisible" title="提交情况" width="1000px" top="5vh">
      <template v-if="subs">
        <div class="subs-head">
          <div class="subs-title">{{ subs.homework.title }}</div>
          <div class="subs-stats">
            <span class="chip">应交 <b>{{ subs.homework.totalStudents }}</b></span>
            <span class="chip">已提交 <b class="text-primary">{{ subs.homework.submittedCount }}</b></span>
            <span class="chip">迟交 <b class="text-warning">{{ subs.homework.lateCount }}</b></span>
            <span class="chip">待批改 <b class="text-danger">{{ subs.homework.pendingReviewCount }}</b></span>
            <span class="chip">已批改 <b class="text-success">{{ subs.homework.reviewedCount }}</b></span>
          </div>
        </div>
        <el-radio-group v-model="subFilter" size="small" class="mb-12">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="ABSENT">未提交</el-radio-button>
          <el-radio-button value="SUBMITTED">待批改</el-radio-button>
          <el-radio-button value="REVIEWED">已批改</el-radio-button>
        </el-radio-group>
        <el-table :data="filteredSubs" max-height="440" size="small">
          <el-table-column label="学号" prop="studentNo" width="100" />
          <el-table-column label="姓名" prop="studentName" width="80" />
          <el-table-column label="提交时间" width="150">
            <template #default="{ row }">
              <template v-if="row.submitTime">
                <div>{{ row.submitTime }}</div>
                <el-tag v-if="row.isLate" type="warning" size="small">迟交</el-tag>
              </template>
            </template>
          </el-table-column>
          <el-table-column label="作答内容 / 附件" min-width="220">
            <template #default="{ row }">
              <template v-if="row.id">
                <div class="ellipsis" :title="row.content">{{ row.content }}</div>
                <AttachmentList v-if="row.attachments && row.attachments.length" :files="row.attachments" />
              </template>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }"><DictTag :dict="REVIEW_STATUS" :value="row.reviewStatus" /></template>
          </el-table-column>
          <el-table-column label="等级" width="70" align="center">
            <template #default="{ row }"><DictTag v-if="row.gradeLevel" :dict="GRADE_LEVEL" :value="row.gradeLevel" /></template>
          </el-table-column>
          <el-table-column label="评语" prop="teacherComment" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.id" link type="primary" @click="openReview(row)">{{ row.reviewStatus === 'REVIEWED' ? '修改' : '批改' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </template>
    </el-dialog>

    <!-- 批改 -->
    <el-dialog v-model="reviewVisible" title="批改作业" width="540px" destroy-on-close>
      <template v-if="reviewTarget">
        <div class="review-student">
          <b>{{ reviewTarget.studentName }}</b>
          <span class="text-sub" style="margin-left: 10px">{{ reviewTarget.submitTime }}</span>
        </div>
        <div class="answer-box pre-wrap">{{ reviewTarget.content || '（无文字作答）' }}</div>
        <AttachmentList v-if="reviewTarget.attachments && reviewTarget.attachments.length" :files="reviewTarget.attachments" class="mb-12" />
        <el-form label-width="80px">
          <el-form-item label="评定等级">
            <el-radio-group v-model="reviewForm.gradeLevel">
              <el-radio-button v-for="k in ['A', 'B', 'C', 'D']" :key="k" :value="k">{{ GRADE_LEVEL[k].label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="评语">
            <el-input v-model="reviewForm.teacherComment" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="写给学生和家长的评语" />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="reviewing" @click="submitReview">提交批改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { homeworkApi, commonApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { HOMEWORK_TYPE, HOMEWORK_STATUS, REVIEW_STATUS, GRADE_LEVEL } from '@/utils/dict'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'
import AttachmentList from '@/components/AttachmentList.vue'
import FileUpload from '@/components/FileUpload.vue'

const route = useRoute()
const store = useUserStore()

const { list, total, loading, query, load, search } = usePaging(
  (q) =>
    homeworkApi.page({
      page: q.page,
      size: q.size,
      keyword: q.keyword || undefined,
      status: q.status || undefined,
      classId: q.classId || undefined,
      subjectId: q.subjectId || undefined
    }),
  { keyword: '', status: '', classId: null, subjectId: null }
)

const classes = ref([])
const subjects = ref([])
const myTeachings = ref([])

onMounted(async () => {
  await load()
  try {
    const [c, s] = await Promise.all([commonApi.classes(), commonApi.subjects()])
    classes.value = c || []
    subjects.value = s || []
    if (store.isTeacher) myTeachings.value = (await commonApi.myTeachings()) || []
    // 从消息中心跳转而来：直接打开指定作业的提交情况
    if (route.query.focus) {
      const target = list.value.find((h) => String(h.id) === String(route.query.focus))
      if (target) openSubmissions(target)
    }
  } catch (e) {
    // 错误提示已统一处理
  }
})

function submitRate(row) {
  if (!row.totalStudents) return 0
  return Math.round((row.submittedCount / row.totalStudents) * 100)
}

// ------------------------------ 布置 / 编辑 ------------------------------
const editVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const emptyForm = () => ({
  id: null,
  title: '',
  content: '',
  homeworkType: 'DAILY',
  classId: classes.value[0]?.id || null,
  subjectId: null,
  dueTime: '',
  requireUpload: false,
  attachments: []
})
const form = reactive(emptyForm())

// 教师：该班任教的科目；若是班主任且该班无任教科目，则可选全部科目
const subjectOptions = computed(() => {
  if (store.isAdmin || !form.classId) return subjects.value
  const ids = myTeachings.value.filter((t) => t.classId === form.classId).map((t) => t.subjectId)
  const list = subjects.value.filter((s) => ids.includes(s.id))
  return list.length ? list : subjects.value
})

const rules = {
  title: [{ required: true, message: '请输入作业标题', trigger: 'blur' }],
  classId: [{ required: true, message: '请选择班级', trigger: 'change' }],
  subjectId: [{ required: true, message: '请选择科目', trigger: 'change' }],
  homeworkType: [{ required: true, message: '请选择作业类型', trigger: 'change' }],
  dueTime: [{ required: true, message: '请选择截止时间', trigger: 'change' }],
  content: [{ required: true, message: '请输入作业内容与要求', trigger: 'blur' }]
}

function onClassChange() {
  form.subjectId = subjectOptions.value[0]?.id || null
}

function openEdit(row) {
  Object.assign(form, emptyForm())
  if (row) {
    Object.assign(form, {
      id: row.id,
      title: row.title,
      content: row.content,
      homeworkType: row.homeworkType,
      classId: row.classId,
      subjectId: row.subjectId,
      dueTime: row.dueTime,
      requireUpload: !!row.requireUpload,
      attachments: row.attachments || []
    })
  } else {
    form.subjectId = subjectOptions.value[0]?.id || null
  }
  editVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.id) await homeworkApi.update(form.id, form)
    else await homeworkApi.create(form)
    ElMessage.success(form.id ? '作业已更新' : '作业已布置，已通知学生和家长')
    editVisible.value = false
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除作业「${row.title}」吗？`, '提示', { type: 'warning' })
    await homeworkApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    // 取消或失败（有提交记录时后端会提示）
  }
}

// ------------------------------ 提交情况 / 批改 ------------------------------
const subsVisible = ref(false)
const subs = ref(null)
const subFilter = ref('')
const filteredSubs = computed(() => {
  const l = subs.value?.list || []
  return subFilter.value ? l.filter((s) => s.reviewStatus === subFilter.value) : l
})

async function openSubmissions(row) {
  subs.value = await homeworkApi.submissions(row.id)
  subFilter.value = ''
  subsVisible.value = true
}

const reviewVisible = ref(false)
const reviewing = ref(false)
const reviewTarget = ref(null)
const reviewForm = reactive({ gradeLevel: 'B', teacherComment: '' })

function openReview(row) {
  reviewTarget.value = row
  reviewForm.gradeLevel = row.gradeLevel || 'B'
  reviewForm.teacherComment = row.teacherComment || ''
  reviewVisible.value = true
}

async function submitReview() {
  reviewing.value = true
  try {
    await homeworkApi.review(reviewTarget.value.id, { ...reviewForm })
    ElMessage.success('批改已提交，学生和家长会收到通知')
    reviewVisible.value = false
    subs.value = await homeworkApi.submissions(subs.value.homework.id)
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    reviewing.value = false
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
.stat {
  font-size: 12px;
  display: block;
  margin-top: 2px;
}
.badge :deep(.el-badge__content) {
  position: static;
  transform: none;
  margin-left: 6px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
.subs-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.subs-title {
  font-weight: 700;
  font-size: 16px;
}
.subs-stats {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.chip {
  background: #f4f6fb;
  border-radius: 14px;
  padding: 4px 12px;
  font-size: 13px;
}
.text-primary {
  color: var(--el-color-primary);
}
.review-student {
  margin-bottom: 10px;
}
.answer-box {
  background: #f7f9fc;
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 12px;
  max-height: 200px;
  overflow: auto;
}
.mb-12 {
  margin-bottom: 12px;
}
</style>
