<template>
  <div class="page">
    <PageHeader title="考试管理" description="创建考试 → 教师录入成绩 → 发布后自动计算排名并通知家长学生">
      <el-button type="primary" icon="Plus" @click="openEdit()">新建考试</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-select v-model="query.gradeName" placeholder="全部年级" clearable style="width: 140px" @change="search">
          <el-option v-for="g in grades" :key="g" :value="g" :label="g" />
        </el-select>
        <el-select v-model="query.termId" placeholder="全部学期" clearable style="width: 220px" @change="search">
          <el-option v-for="t in terms" :key="t.id" :value="t.id" :label="t.termName" />
        </el-select>
      </div>

      <el-table :data="list" :empty-text="'暂无考试'" v-loading="loading">
        <el-table-column label="考试名称" prop="examName" min-width="150" />
        <el-table-column label="年级" prop="gradeName" width="90" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }"><DictTag :dict="EXAM_TYPE" :value="row.examType" /></template>
        </el-table-column>
        <el-table-column label="考试日期" prop="examDate" width="120" />
        <el-table-column label="所属学期" prop="termName" min-width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><DictTag :dict="EXAM_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="说明" prop="description" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" icon="EditPen" :disabled="row.status === 'PUBLISHED'" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'ENTRY'" link type="success" icon="Promotion" @click="publish(row)">发布</el-button>
            <el-button v-else link type="warning" icon="RefreshLeft" @click="unpublish(row)">撤销发布</el-button>
            <el-button link type="danger" icon="Delete" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" />
      </div>
    </div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑考试' : '新建考试'" width="560px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="考试名称" prop="examName">
          <el-input v-model="form.examName" placeholder="如：期中考试" maxlength="100" />
        </el-form-item>
        <el-form-item label="所属学期" prop="termId">
          <el-select v-model="form.termId" style="width: 100%">
            <el-option v-for="t in terms" :key="t.id" :value="t.id" :label="t.termName" />
          </el-select>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="参考年级" prop="gradeName">
              <el-select v-model="form.gradeName" style="width: 100%">
                <el-option v-for="g in grades" :key="g" :value="g" :label="g" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="考试类型" prop="examType">
              <el-select v-model="form.examType" style="width: 100%">
                <el-option v-for="(v, k) in EXAM_TYPE" :key="k" :value="k" :label="v.label" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="考试日期" prop="examDate">
          <el-date-picker v-model="form.examDate" type="date" value-format="YYYY-MM-DD" placeholder="选择考试日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="说明" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" placeholder="考试范围、注意事项等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { scoreApi, commonApi } from '@/api'
import { EXAM_TYPE, EXAM_STATUS } from '@/utils/dict'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'

// 考试接口一次返回完整列表，这里在前端分页展示
const all = ref([])
const loading = ref(false)
const page = ref(1)
const size = 10
const query = reactive({ gradeName: '', termId: null })
const total = computed(() => all.value.length)
const list = computed(() => all.value.slice((page.value - 1) * size, page.value * size))

async function load() {
  loading.value = true
  try {
    all.value = (await scoreApi.exams({ gradeName: query.gradeName || undefined, termId: query.termId || undefined })) || []
  } catch (e) {
    all.value = []
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

const grades = ref([])
const terms = ref([])
const editVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const form = reactive({ id: null, examName: '', termId: null, gradeName: '', examType: 'MONTHLY', examDate: '', description: '' })

const rules = {
  examName: [{ required: true, message: '请输入考试名称', trigger: 'blur' }],
  termId: [{ required: true, message: '请选择所属学期', trigger: 'change' }],
  gradeName: [{ required: true, message: '请选择参考年级', trigger: 'change' }],
  examType: [{ required: true, message: '请选择考试类型', trigger: 'change' }],
  examDate: [{ required: true, message: '请选择考试日期', trigger: 'change' }]
}

onMounted(async () => {
  await load()
  try {
    const [c, t] = await Promise.all([commonApi.classes(), commonApi.terms()])
    grades.value = [...new Set((c || []).map((x) => x.gradeName))].sort()
    terms.value = t || []
    form.termId = (t || []).find((x) => x.isCurrent === 1)?.id || terms.value[0]?.id || null
    form.gradeName = grades.value[0] || ''
  } catch (e) {
    // 错误提示已统一处理
  }
})

function openEdit(row) {
  Object.assign(form, {
    id: null,
    examName: '',
    termId: terms.value[0]?.id || null,
    gradeName: grades.value[0] || '',
    examType: 'MONTHLY',
    examDate: '',
    description: ''
  })
  if (row) Object.assign(form, row)
  editVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await scoreApi.saveExam(form.id, form)
    ElMessage.success('考试已保存')
    editVisible.value = false
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

async function publish(row) {
  try {
    await ElMessageBox.confirm(
      `发布「${row.examName}」后将计算班级、年级排名，并向${row.gradeName}全体学生和家长推送通知，确定发布？`,
      '发布考试',
      { type: 'info', confirmButtonText: '确认发布' }
    )
    await scoreApi.publishExam(row.id)
    ElMessage.success('考试已发布')
    load()
  } catch (e) {
    // 取消或失败
  }
}

async function unpublish(row) {
  try {
    await ElMessageBox.confirm(`撤销发布后学生与家长将无法查看「${row.examName}」成绩，教师可继续修改成绩。确定撤销？`, '撤销发布', { type: 'warning' })
    await scoreApi.unpublishExam(row.id)
    ElMessage.success('已撤销发布')
    load()
  } catch (e) {
    // 取消或失败
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`删除考试「${row.examName}」将同时删除其全部成绩数据，且不可恢复。确定删除？`, '删除考试', { type: 'warning' })
    await scoreApi.removeExam(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    // 取消或失败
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
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
