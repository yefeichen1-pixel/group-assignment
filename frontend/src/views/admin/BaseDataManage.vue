<template>
  <div class="page">
    <PageHeader title="基础数据" description="维护课程科目、学年学期与教师任课安排" />

    <el-tabs v-model="tab" class="card tabs-card">
      <!-- ------------------------------ 科目 ------------------------------ -->
      <el-tab-pane label="课程科目" name="subject">
        <div class="toolbar">
          <el-button type="primary" icon="Plus" @click="openSubject()">新增科目</el-button>
          <span class="text-sub" style="font-size: 12px">已有成绩、作业或任课数据的科目不能删除，可改为停用</span>
        </div>
        <el-table :data="subjects" v-loading="loadingAll">
          <el-table-column label="排序" prop="sortOrder" width="90" align="center" />
          <el-table-column label="科目名称" prop="subjectName" min-width="220" />
          <el-table-column label="满分" width="140" align="center">
            <template #default="{ row }">{{ num(row.fullScore) }} 分</template>
          </el-table-column>
          <el-table-column label="状态" width="120" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="plain">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" min-width="180">
            <template #default="{ row }">
              <el-button link type="primary" icon="EditPen" @click="openSubject(row)">编辑</el-button>
              <el-button link type="danger" icon="Delete" @click="removeSubject(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ------------------------------ 学期 ------------------------------ -->
      <el-tab-pane label="学年学期" name="term">
        <div class="toolbar">
          <el-button type="primary" icon="Plus" @click="openTerm()">新增学期</el-button>
          <span class="text-sub" style="font-size: 12px">当前学期用于新布置的作业、新录入的成长记录归属；已有业务数据的学期不能删除</span>
        </div>
        <el-table :data="terms" v-loading="loadingAll">
          <el-table-column label="学期名称" prop="termName" min-width="200" />
          <el-table-column label="学年" prop="schoolYear" width="120" />
          <el-table-column label="类型" width="100">
            <template #default="{ row }">{{ row.termType === 1 ? '第一学期' : '第二学期' }}</template>
          </el-table-column>
          <el-table-column label="起止日期" width="230">
            <template #default="{ row }">{{ row.startDate }} ~ {{ row.endDate }}</template>
          </el-table-column>
          <el-table-column label="当前学期" width="100" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.isCurrent === 1" type="success" size="small" effect="dark">当前</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="240">
            <template #default="{ row }">
              <el-button link type="primary" icon="EditPen" @click="openTerm(row)">编辑</el-button>
              <el-button v-if="row.isCurrent !== 1" link type="success" icon="Switch" @click="setCurrent(row)">设为当前学期</el-button>
              <el-button link type="danger" icon="Delete" @click="removeTerm(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ------------------------------ 任课安排 ------------------------------ -->
      <el-tab-pane label="任课安排" name="teaching">
        <div class="toolbar">
          <el-select v-model="classId" placeholder="请选择班级" style="width: 180px" @change="loadTeachings">
            <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
          </el-select>
          <el-button icon="Plus" :disabled="!classId" @click="addRow">添加一行</el-button>
          <el-button type="primary" plain :disabled="!classId || !dirty" :loading="savingTeachings" @click="saveTeachings">保存任课安排</el-button>
          <el-button :disabled="!dirty" @click="loadTeachings">撤销修改</el-button>
        </div>
        <el-alert type="info" show-icon :closable="false" class="mb-12">
          <template #title>
            每个班级的每个科目只能安排一位任课教师；保存后将整体替换该班级的任课安排。任课教师才能录入该班该科成绩、布置作业。
          </template>
        </el-alert>
        <el-table :data="rows" v-loading="teachingLoading">
          <el-table-column label="序号" width="60" align="center">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="教师" min-width="220">
            <template #default="{ row }">
              <el-select v-model="row.teacherId" filterable placeholder="选择教师" style="width: 100%" @change="dirty = true">
                <el-option v-for="t in teachers" :key="t.id" :value="t.id" :label="`${t.realName}（${t.username}）`" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="科目" min-width="160">
            <template #default="{ row }">
              <el-select v-model="row.subjectId" placeholder="选择科目" style="width: 100%" @change="dirty = true">
                <el-option v-for="s in subjects" :key="s.id" :value="s.id" :label="s.subjectName" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="班主任" width="90" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.teacherId && row.teacherId === headTeacherId" size="small" type="warning" effect="plain">班主任</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ $index }">
              <el-button link type="danger" icon="Delete" @click="rows.splice($index, 1); dirty = true">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!teachingLoading && classId && !rows.length" description="该班级暂无任课安排" />
      </el-tab-pane>
    </el-tabs>

    <!-- 科目编辑 -->
    <el-dialog v-model="subjectVisible" :title="subjectForm.id ? '编辑科目' : '新增科目'" width="440px" destroy-on-close>
      <el-form ref="subjectRef" :model="subjectForm" :rules="subjectRules" label-width="90px">
        <el-form-item label="科目名称" prop="subjectName">
          <el-input v-model="subjectForm.subjectName" maxlength="50" />
        </el-form-item>
        <el-form-item label="满分" prop="fullScore">
          <el-input-number v-model="subjectForm.fullScore" :min="1" :max="999" :step="50" style="width: 100%" />
        </el-form-item>
        <el-form-item label="排序" prop="sortOrder">
          <el-input-number v-model="subjectForm.sortOrder" :min="0" :max="99" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="subjectForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="subjectVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingSubject" @click="saveSubject">保存</el-button>
      </template>
    </el-dialog>

    <!-- 学期编辑 -->
    <el-dialog v-model="termVisible" :title="termForm.id ? '编辑学期' : '新增学期'" width="480px" destroy-on-close>
      <el-form ref="termRef" :model="termForm" :rules="termRules" label-width="90px">
        <el-form-item label="学期名称" prop="termName">
          <el-input v-model="termForm.termName" placeholder="如：2026-2027学年第一学期" />
        </el-form-item>
        <el-form-item label="学年" prop="schoolYear">
          <el-input v-model="termForm.schoolYear" placeholder="如：2026-2027" />
        </el-form-item>
        <el-form-item label="学期" prop="termType">
          <el-radio-group v-model="termForm.termType">
            <el-radio :value="1">第一学期</el-radio>
            <el-radio :value="2">第二学期</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="开学日期" prop="startDate">
          <el-date-picker v-model="termForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束日期" prop="endDate">
          <el-date-picker v-model="termForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="termVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingTerm" @click="saveTerm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi, commonApi } from '@/api'
import { num } from '@/utils/format'
import PageHeader from '@/components/PageHeader.vue'

const route = useRoute()
const tab = ref(route.query.tab || 'subject')

const classes = ref([])
const teachers = ref([])
const subjects = ref([])
const terms = ref([])
const loadingAll = ref(false)

onMounted(async () => {
  loadingAll.value = true
  try {
    const [c, t, tm, s] = await Promise.all([commonApi.classes(), commonApi.teachers(), commonApi.terms(), adminApi.subjects()])
    classes.value = c || []
    teachers.value = t || []
    terms.value = tm || []
    subjects.value = s || []
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    loadingAll.value = false
  }
})

// ------------------------------ 科目 ------------------------------
const subjectVisible = ref(false)
const savingSubject = ref(false)
const subjectRef = ref(null)
const subjectForm = reactive({ id: null, subjectName: '', fullScore: 100, sortOrder: 99, status: 1 })
const subjectRules = {
  subjectName: [{ required: true, message: '请输入科目名称', trigger: 'blur' }],
  fullScore: [{ required: true, message: '请输入满分', trigger: 'change' }]
}

function openSubject(row) {
  Object.assign(subjectForm, row ? { ...row, fullScore: Number(row.fullScore) } : { id: null, subjectName: '', fullScore: 100, sortOrder: subjects.value.length + 1, status: 1 })
  subjectVisible.value = true
}

async function saveSubject() {
  await subjectRef.value.validate()
  savingSubject.value = true
  try {
    await adminApi.saveSubject(subjectForm.id, subjectForm)
    ElMessage.success('科目已保存')
    subjectVisible.value = false
    subjects.value = (await adminApi.subjects()) || []
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingSubject.value = false
  }
}

async function removeSubject(row) {
  try {
    await ElMessageBox.confirm(`确定删除科目「${row.subjectName}」吗？`, '提示', { type: 'warning' })
    await adminApi.removeSubject(row.id)
    ElMessage.success('已删除')
    subjects.value = (await adminApi.subjects()) || []
  } catch (e) {
    // 取消或失败
  }
}

// ------------------------------ 学期 ------------------------------
const termVisible = ref(false)
const savingTerm = ref(false)
const termRef = ref(null)
const termForm = reactive({ id: null, termName: '', schoolYear: '', termType: 1, startDate: '', endDate: '' })
const termRules = {
  termName: [{ required: true, message: '请输入学期名称', trigger: 'blur' }],
  schoolYear: [{ required: true, message: '请输入学年', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择开学日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }]
}

function openTerm(row) {
  Object.assign(
    termForm,
    row
      ? { id: row.id, termName: row.termName, schoolYear: row.schoolYear, termType: row.termType, startDate: row.startDate, endDate: row.endDate }
      : { id: null, termName: '', schoolYear: '', termType: 1, startDate: '', endDate: '' }
  )
  termVisible.value = true
}

async function saveTerm() {
  await termRef.value.validate()
  savingTerm.value = true
  try {
    await adminApi.saveTerm(termForm.id, termForm)
    ElMessage.success('学期已保存')
    termVisible.value = false
    terms.value = (await commonApi.terms()) || []
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingTerm.value = false
  }
}

async function setCurrent(row) {
  await adminApi.setCurrentTerm(row.id)
  ElMessage.success(`已将「${row.termName}」设为当前学期`)
  terms.value = (await commonApi.terms()) || []
}

async function removeTerm(row) {
  try {
    await ElMessageBox.confirm(`确定删除学期「${row.termName}」吗？`, '提示', { type: 'warning' })
    await adminApi.removeTerm(row.id)
    ElMessage.success('已删除')
    terms.value = (await commonApi.terms()) || []
  } catch (e) {
    // 取消或失败
  }
}

// ------------------------------ 任课安排 ------------------------------
const classId = ref(null)
const teachingLoading = ref(false)
const savingTeachings = ref(false)
const rows = ref([])
const dirty = ref(false)
const headTeacherId = computed(() => classes.value.find((c) => c.id === classId.value)?.headTeacherId || null)

async function loadTeachings() {
  dirty.value = false
  if (!classId.value) {
    rows.value = []
    return
  }
  teachingLoading.value = true
  try {
    rows.value = ((await adminApi.teachings({ classId: classId.value })) || []).map((t) => ({ teacherId: t.teacherId, subjectId: t.subjectId }))
  } catch (e) {
    rows.value = []
  } finally {
    teachingLoading.value = false
  }
}

function addRow() {
  rows.value.push({ teacherId: null, subjectId: null })
  dirty.value = true
}

async function saveTeachings() {
  const items = rows.value.filter((r) => r.teacherId && r.subjectId)
  if (items.length !== rows.value.length) {
    ElMessage.warning('存在未选择教师或科目的行，请补全或移除')
    return
  }
  savingTeachings.value = true
  try {
    await adminApi.saveTeachings({ classId: classId.value, items })
    ElMessage.success('任课安排已保存')
    await loadTeachings()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingTeachings.value = false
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
.mb-12 {
  margin-bottom: 12px;
}
</style>
