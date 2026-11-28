<template>
  <div class="page">
    <PageHeader title="成长档案" description="记录学生在六个维度的表现，撰写学期评语，形成完整的成长轨迹">
      <el-button v-if="tab === 'records'" type="primary" icon="Plus" @click="openRecord()">新增记录</el-button>
      <el-button v-else type="primary" icon="EditPen" @click="openComment()">撰写评语</el-button>
    </PageHeader>

    <el-tabs v-model="tab" class="card tabs-card">
      <!-- ------------------------------ 成长记录 ------------------------------ -->
      <el-tab-pane label="成长记录" name="records">
        <div class="toolbar">
          <el-select v-model="rq.classId" placeholder="全部班级" clearable style="width: 150px" @change="searchRecords">
            <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
          </el-select>
          <el-select v-model="rq.category" placeholder="全部维度" clearable style="width: 140px" @change="searchRecords">
            <el-option v-for="(v, k) in GROWTH_CATEGORY" :key="k" :value="k" :label="v.label" />
          </el-select>
          <el-input v-model="rq.keyword" placeholder="搜索标题" clearable style="width: 200px" @keyup.enter="searchRecords" @clear="searchRecords">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
        <el-table :data="records" v-loading="recordLoading">
          <el-table-column label="日期" prop="recordDate" width="120" />
          <el-table-column label="学生" width="150">
            <template #default="{ row }">
              <div>{{ row.studentName }}</div>
              <div class="text-sub">{{ row.className }}</div>
            </template>
          </el-table-column>
          <el-table-column label="维度" width="110">
            <template #default="{ row }"><DictTag :dict="GROWTH_CATEGORY" :value="row.category" /></template>
          </el-table-column>
          <el-table-column label="标题" prop="title" min-width="180" show-overflow-tooltip />
          <el-table-column label="内容" prop="content" min-width="260" show-overflow-tooltip />
          <el-table-column label="附件" width="80" align="center">
            <template #default="{ row }">
              <el-link v-if="row.attachments && row.attachments.length" :href="row.attachments[0].url" target="_blank" type="primary" icon="Paperclip">
                {{ row.attachments.length }}
              </el-link>
              <span v-else class="text-sub">—</span>
            </template>
          </el-table-column>
          <el-table-column label="记录人" prop="recorderName" width="90" />
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" icon="EditPen" @click="openRecord(row)">编辑</el-button>
              <el-button link type="danger" icon="Delete" @click="removeRecord(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination layout="total, prev, pager, next" :total="recordTotal" v-model:current-page="rq.page" :page-size="rq.size" @current-change="loadRecords" />
        </div>
      </el-tab-pane>

      <!-- ------------------------------ 学期评语 ------------------------------ -->
      <el-tab-pane label="学期评语" name="comments">
        <div class="toolbar">
          <el-select v-model="cq.termId" placeholder="全部学期" clearable style="width: 210px" @change="searchComments">
            <el-option v-for="t in terms" :key="t.id" :value="t.id" :label="t.termName" />
          </el-select>
          <el-select v-model="cq.classId" placeholder="全部班级" clearable style="width: 150px" @change="searchComments">
            <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
          </el-select>
          <span class="text-sub" style="font-size: 12px">仅班主任可撰写本班学生的评语；发布后家长与学生可见</span>
        </div>
        <el-table :data="comments" v-loading="commentLoading">
          <el-table-column label="学期" prop="termName" width="190" show-overflow-tooltip />
          <el-table-column label="学生" width="150">
            <template #default="{ row }">
              <div>{{ row.studentName }}</div>
              <div class="text-sub">{{ row.className }}</div>
            </template>
          </el-table-column>
          <el-table-column label="评语内容" prop="content" min-width="300" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }"><DictTag :dict="COMMENT_STATUS" :value="row.status" /></template>
          </el-table-column>
          <el-table-column label="发布时间" prop="publishTime" width="160" />
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" icon="EditPen" @click="openComment(row)">编辑</el-button>
              <el-button v-if="row.status === 'DRAFT'" link type="success" icon="Promotion" @click="publishComment(row)">发布</el-button>
              <el-button link type="danger" icon="Delete" @click="removeComment(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination layout="total, prev, pager, next" :total="commentTotal" v-model:current-page="cq.page" :page-size="cq.size" @current-change="loadComments" />
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 新增 / 编辑成长记录 -->
    <el-dialog v-model="recordVisible" :title="recordForm.id ? '编辑成长记录' : '新增成长记录'" width="600px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="recordRef" :model="recordForm" :rules="recordRules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="班级" prop="classId">
              <el-select v-model="recordForm.classId" style="width: 100%" @change="onRecordClassChange">
                <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学生" prop="studentId">
              <el-select v-model="recordForm.studentId" filterable style="width: 100%" placeholder="输入姓名搜索">
                <el-option v-for="s in students" :key="s.id" :value="s.id" :label="`${s.realName}（${s.studentNo}）`" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="维度" prop="category">
              <el-select v-model="recordForm.category" style="width: 100%">
                <el-option v-for="(v, k) in GROWTH_CATEGORY" :key="k" :value="k" :label="v.label" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="记录日期" prop="recordDate">
              <el-date-picker v-model="recordForm.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="标题" prop="title">
          <el-input v-model="recordForm.title" maxlength="200" show-word-limit placeholder="如：荣获校级“学习之星”" />
        </el-form-item>
        <el-form-item label="内容" prop="content">
          <el-input v-model="recordForm.content" type="textarea" :rows="5" placeholder="具体表现、获奖情况等" />
        </el-form-item>
        <el-form-item label="附件">
          <FileUpload v-model="recordForm.attachments" :limit="3" tip="证书照片、活动照片等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="recordVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingRecord" @click="saveRecord">保存</el-button>
      </template>
    </el-dialog>

    <!-- 撰写 / 编辑评语 -->
    <el-dialog v-model="commentVisible" :title="commentForm.id ? '编辑学期评语' : '撰写学期评语'" width="600px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="commentRef" :model="commentForm" :rules="commentRules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="班级" prop="classId">
              <el-select v-model="commentForm.classId" style="width: 100%" @change="onCommentClassChange">
                <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学生" prop="studentId">
              <el-select v-model="commentForm.studentId" filterable style="width: 100%" placeholder="输入姓名搜索">
                <el-option v-for="s in students" :key="s.id" :value="s.id" :label="`${s.realName}（${s.studentNo}）`" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="学期" prop="termId">
          <el-select v-model="commentForm.termId" style="width: 100%">
            <el-option v-for="t in terms" :key="t.id" :value="t.id" :label="t.termName" />
          </el-select>
        </el-form-item>
        <el-form-item label="评语" prop="content">
          <el-input v-model="commentForm.content" type="textarea" :rows="9" placeholder="从德、智、体、美、劳等方面描述学生本学期的表现，并提出期望" />
        </el-form-item>
        <el-form-item label="立即发布">
          <el-switch v-model="commentForm.publish" active-text="保存后立即发布，家长与学生可见" inactive-text="保存为草稿" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="commentVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingComment" @click="saveComment">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { growthApi, commonApi } from '@/api'
import { GROWTH_CATEGORY, COMMENT_STATUS } from '@/utils/dict'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'
import FileUpload from '@/components/FileUpload.vue'

const tab = ref('records')
const classes = ref([])
const terms = ref([])
const students = ref([])

onMounted(async () => {
  try {
    const [c, t] = await Promise.all([commonApi.classes(), commonApi.terms()])
    classes.value = c || []
    terms.value = t || []
  } catch (e) {
    // 错误提示已统一处理
  }
  loadRecords()
  loadComments()
})

// ------------------------------ 成长记录 ------------------------------
const records = ref([])
const recordTotal = ref(0)
const recordLoading = ref(false)
const rq = reactive({ page: 1, size: 10, classId: null, category: '', keyword: '' })

async function loadRecords() {
  recordLoading.value = true
  try {
    const data = await growthApi.records({
      page: rq.page,
      size: rq.size,
      category: rq.category || undefined,
      keyword: rq.keyword || undefined,
      classId: rq.classId || undefined
    })
    records.value = data.list || []
    recordTotal.value = data.total || 0
  } catch (e) {
    records.value = []
  } finally {
    recordLoading.value = false
  }
}

function searchRecords() {
  rq.page = 1
  loadRecords()
}

const recordVisible = ref(false)
const savingRecord = ref(false)
const recordRef = ref(null)
const emptyRecord = () => ({
  id: null,
  classId: null,
  studentId: null,
  category: 'MORAL',
  title: '',
  content: '',
  recordDate: new Date().toISOString().slice(0, 10),
  termId: null,
  attachments: []
})
const recordForm = reactive(emptyRecord())
const recordRules = {
  studentId: [{ required: true, message: '请选择学生', trigger: 'change' }],
  category: [{ required: true, message: '请选择维度', trigger: 'change' }],
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入内容', trigger: 'blur' }],
  recordDate: [{ required: true, message: '请选择记录日期', trigger: 'change' }]
}

async function loadStudents(classId) {
  if (!classId) {
    students.value = []
    return
  }
  students.value = (await commonApi.students(classId)) || []
}

function onRecordClassChange() {
  recordForm.studentId = null
  loadStudents(recordForm.classId)
}

async function openRecord(row) {
  Object.assign(recordForm, emptyRecord())
  if (row) {
    // 编辑时按学生所在班级加载名单，保证下拉框可显示
    const cls = classes.value.find((c) => c.className === row.className)
    recordForm.classId = cls?.id || null
    await loadStudents(recordForm.classId)
    Object.assign(recordForm, {
      id: row.id,
      studentId: row.studentId,
      category: row.category,
      title: row.title,
      content: row.content,
      recordDate: row.recordDate,
      termId: row.termId,
      attachments: row.attachments || []
    })
  } else {
    recordForm.classId = classes.value[0]?.id || null
    await loadStudents(recordForm.classId)
  }
  recordVisible.value = true
}

async function saveRecord() {
  await recordRef.value.validate()
  savingRecord.value = true
  try {
    await growthApi.saveRecord(recordForm.id, recordForm)
    ElMessage.success('成长记录已保存')
    recordVisible.value = false
    loadRecords()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingRecord.value = false
  }
}

async function removeRecord(row) {
  try {
    await ElMessageBox.confirm(`确定删除记录「${row.title}」吗？`, '提示', { type: 'warning' })
    await growthApi.removeRecord(row.id)
    ElMessage.success('已删除')
    loadRecords()
  } catch (e) {
    // 取消或失败
  }
}

// ------------------------------ 学期评语 ------------------------------
const comments = ref([])
const commentTotal = ref(0)
const commentLoading = ref(false)
const cq = reactive({ page: 1, size: 10, termId: null, classId: null })

async function loadComments() {
  commentLoading.value = true
  try {
    const data = await growthApi.comments({
      page: cq.page,
      size: cq.size,
      termId: cq.termId || undefined,
      classId: cq.classId || undefined
    })
    comments.value = data.list || []
    commentTotal.value = data.total || 0
  } catch (e) {
    comments.value = []
  } finally {
    commentLoading.value = false
  }
}

function searchComments() {
  cq.page = 1
  loadComments()
}

const commentVisible = ref(false)
const savingComment = ref(false)
const commentRef = ref(null)
const emptyComment = () => ({ id: null, classId: null, studentId: null, termId: null, content: '', publish: true })
const commentForm = reactive(emptyComment())
const commentRules = {
  studentId: [{ required: true, message: '请选择学生', trigger: 'change' }],
  termId: [{ required: true, message: '请选择学期', trigger: 'change' }],
  content: [{ required: true, message: '请输入评语', trigger: 'blur' }]
}

function onCommentClassChange() {
  commentForm.studentId = null
  loadStudents(commentForm.classId)
}

async function openComment(row) {
  Object.assign(commentForm, emptyComment())
  if (row) {
    const cls = classes.value.find((c) => c.className === row.className)
    commentForm.classId = cls?.id || null
    await loadStudents(commentForm.classId)
    Object.assign(commentForm, { id: row.id, studentId: row.studentId, termId: row.termId, content: row.content, publish: false })
  } else {
    commentForm.classId = classes.value[0]?.id || null
    commentForm.termId = terms.value.find((t) => t.isCurrent === 1)?.id || terms.value[0]?.id || null
    await loadStudents(commentForm.classId)
  }
  commentVisible.value = true
}

async function saveComment() {
  await commentRef.value.validate()
  savingComment.value = true
  try {
    await growthApi.saveComment(commentForm.id, commentForm)
    ElMessage.success(commentForm.publish ? '评语已发布' : '评语已保存为草稿')
    commentVisible.value = false
    loadComments()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingComment.value = false
  }
}

async function publishComment(row) {
  await growthApi.publishComment(row.id)
  ElMessage.success('评语已发布，家长与学生可查看')
  loadComments()
}

async function removeComment(row) {
  try {
    await ElMessageBox.confirm(`确定删除 ${row.studentName} 的学期评语吗？`, '提示', { type: 'warning' })
    await growthApi.removeComment(row.id)
    ElMessage.success('已删除')
    loadComments()
  } catch (e) {
    // 取消或失败
  }
}
</script>

<style scoped>
.tabs-card {
  padding-top: 6px;
}
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  margin-bottom: 12px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
