<template>
  <div class="page">
    <PageHeader title="成绩录入" description="选择考试、班级与科目后录入成绩；考试发布后家长与学生可见">
      <el-button icon="Download" :disabled="!canEnter" @click="downloadTemplate">下载模板</el-button>
      <el-button icon="Upload" :disabled="!canEnter" @click="openImport">Excel 导入</el-button>
    </PageHeader>

    <div class="card">
      <div class="selectors">
        <span class="label">考试</span>
        <el-select v-model="examId" placeholder="请选择考试" style="width: 230px" @change="onExamChange">
          <el-option v-for="e in exams" :key="e.id" :value="e.id" :label="`${e.examName}（${e.gradeName}）`">
            <span class="option-label">{{ e.examName }}（{{ e.gradeName }}）</span>
            <DictTag :dict="EXAM_STATUS" :value="e.status" />
          </el-option>
        </el-select>
        <span class="label">班级</span>
        <el-select v-model="classId" placeholder="请选择班级" style="width: 150px" @change="loadEntry">
          <el-option v-for="c in availableClasses" :key="c.id" :value="c.id" :label="c.className" />
        </el-select>
        <span class="label">科目</span>
        <el-select v-model="subjectId" placeholder="请选择科目" style="width: 130px" @change="loadEntry">
          <el-option v-for="s in availableSubjects" :key="s.id" :value="s.id" :label="s.subjectName" />
        </el-select>
        <el-tag v-if="readonly" type="warning" show-icon>该考试已发布，成绩为只读</el-tag>
      </div>
    </div>

    <div v-if="rows.length || loading" class="card table-card" v-loading="loading">
      <div class="card-title">
        <span>
          成绩明细
          <span class="sub">满分 {{ num(fullScore) }} 分 · 已录入 {{ entered }} / {{ rows.length }} 人{{ dirtyCount ? ` · ${dirtyCount} 处修改未保存` : '' }}</span>
        </span>
        <div class="flex gap-8">
          <el-button :disabled="!dirtyCount" @click="loadEntry">放弃修改</el-button>
          <el-button type="primary" icon="Check" :disabled="readonly || !dirtyCount" :loading="saving" @click="save">保存录入</el-button>
        </div>
      </div>

      <el-table :data="rows" stripe>
        <el-table-column label="学号" prop="studentNo" width="120" />
        <el-table-column label="姓名" prop="studentName" width="110" />
        <el-table-column label="成绩" width="200">
          <template #default="{ row }">
            <el-input
              v-model="row.scoreText"
              class="score-input"
              size="small"
              :disabled="readonly"
              :class="{ 'is-error': row.error }"
              placeholder="未录入"
              @input="markDirty(row)"
              @blur="normalize(row)"
            />
            <el-tag v-if="row.dirty" size="small" type="warning" class="ml-8">未保存</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.remark" placeholder="缺考 / 免考等" size="small" :disabled="readonly" @input="markDirty(row)" />
          </template>
        </el-table-column>
        <el-table-column label="班级排名" width="92" align="center">
          <template #default="{ row }">{{ row.classRank ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="年级排名" width="92" align="center">
          <template #default="{ row }">{{ row.gradeRank ?? '—' }}</template>
        </el-table-column>
      </el-table>
    </div>
    <el-empty v-else-if="!loading && !canEnter" description="请先选择考试、班级与科目" :image-size="90" />
    <el-empty v-else-if="!loading" description="该班级暂无学生" :image-size="90" />

    <!-- Excel 导入 -->
    <el-dialog v-model="importVisible" title="Excel 导入成绩" width="540px" destroy-on-close>
      <el-alert type="info" :closable="false" show-icon class="mb-12" title="模板列：学号、姓名、成绩、备注">
        建议先“下载模板”（已预填本班学生名单），填写成绩列后在此上传；成绩留空表示缺考/未录入。
      </el-alert>
      <el-upload
        drag
        :auto-upload="false"
        :limit="1"
        accept=".xlsx"
        :on-change="onPickFile"
        :on-remove="onRemoveFile"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽文件到此处，或 <em>点击选择</em></div>
      </el-upload>
      <div v-if="importResult" class="import-result">
        <div>
          共 {{ importResult.total }} 行，成功 <b class="text-success">{{ importResult.success }}</b> 行，失败
          <b class="text-danger">{{ importResult.fail }}</b> 行
        </div>
        <div v-for="e in importResult.errors" :key="e" class="text-danger">{{ e }}</div>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :disabled="!file" :loading="importing" @click="doImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { scoreApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { EXAM_STATUS } from '@/utils/dict'
import { num } from '@/utils/format'
import { useScoreScope } from '@/composables/useScoreScope'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'

const store = useUserStore()
const { exams, examId, classId, subjectId, init, currentExam, availableClasses, availableSubjects } = useScoreScope()

const loading = ref(false)
const saving = ref(false)
const rows = ref([])

const fullScore = computed(() => subjects.value.find((s) => s.id === subjectId.value)?.fullScore || 100)
const subjects = computed(() => availableSubjects.value)
const readonly = computed(() => currentExam.value?.status !== 'ENTRY' && !store.isAdmin)
const canEnter = computed(() => !!(examId.value && classId.value && subjectId.value))
const entered = computed(() => rows.value.filter((r) => String(r.scoreText).trim() !== '').length)
const dirtyCount = computed(() => rows.value.filter((r) => r.dirty).length)

onMounted(async () => {
  await init()
  const entry = exams.value.find((e) => e.status === 'ENTRY') || exams.value[0]
  if (entry) {
    examId.value = entry.id
    onExamChange()
  }
})

function onExamChange() {
  classId.value = availableClasses.value[0]?.id || null
  subjectId.value = availableSubjects.value[0]?.id || null
  loadEntry()
}

async function loadEntry() {
  if (!canEnter.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const data = await scoreApi.entry({ examId: examId.value, classId: classId.value, subjectId: subjectId.value })
    rows.value = (data || []).map((r) => ({
      ...r,
      // 输入框绑定字符串，空串表示未录入
      scoreText: r.score === null || r.score === undefined ? '' : String(r.score),
      remark: r.remark || '',
      dirty: false,
      error: false
    }))
  } catch (e) {
    rows.value = []
  } finally {
    loading.value = false
  }
}

function isValidScore(text) {
  if (text === '') return true
  const n = Number(text)
  return Number.isFinite(n) && n >= 0 && n <= Number(fullScore.value)
}

/** 输入过程中实时标记“未保存”；格式错误即时提示 */
function markDirty(row) {
  row.dirty = true
  row.error = !isValidScore(String(row.scoreText ?? '').trim())
}

/** 失焦时规范化输入：去掉首尾空格 */
function normalize(row) {
  row.scoreText = String(row.scoreText ?? '').trim()
  row.error = !isValidScore(row.scoreText)
}

async function save() {
  const dirtyRows = rows.value.filter((r) => r.dirty)
  if (!dirtyRows.length) return
  // 先整体校验，再统一提交
  for (const row of dirtyRows) normalize(row)
  const invalid = dirtyRows.find((r) => r.error)
  if (invalid) {
    ElMessage.warning(`学生「${invalid.studentName}」的成绩必须是 0 ~ ${num(fullScore.value)} 之间的数字`)
    return
  }
  const items = dirtyRows.map((r) => ({
    studentId: r.studentId,
    score: r.scoreText === '' ? null : Number(r.scoreText),
    remark: r.remark.trim() || null
  }))
  saving.value = true
  try {
    await scoreApi.saveBatch({ examId: examId.value, classId: classId.value, subjectId: subjectId.value, items })
    ElMessage.success(`已保存 ${items.length} 名学生的成绩`)
    await loadEntry()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

async function downloadTemplate() {
  const exam = currentExam.value
  const cls = availableClasses.value.find((c) => c.id === classId.value)
  await scoreApi.importTemplate(
    { examId: examId.value, classId: classId.value, subjectId: subjectId.value },
    `${exam?.examName || ''}-${cls?.className || ''}-成绩录入表.xlsx`
  )
}

const importVisible = ref(false)
const importing = ref(false)
const file = ref(null)
const importResult = ref(null)

function openImport() {
  file.value = null
  importResult.value = null
  importVisible.value = true
}

function onPickFile(uploadFile) {
  file.value = uploadFile.raw
}

function onRemoveFile() {
  file.value = null
}

async function doImport() {
  importing.value = true
  try {
    importResult.value = await scoreApi.importScores(file.value, {
      examId: examId.value,
      classId: classId.value,
      subjectId: subjectId.value
    })
    ElMessage.success(`导入完成：成功 ${importResult.value.success} 行`)
    await loadEntry()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    importing.value = false
  }
}
</script>

<style scoped>
.score-input {
  width: 110px;
}
.score-input :deep(.el-input__inner) {
  text-align: center;
}
:deep(.score-input.is-error .el-input__wrapper) {
  box-shadow: 0 0 0 1px var(--el-color-danger) inset;
}
.selectors {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.label {
  color: var(--hsp-text-sub);
  font-size: 13px;
}
.option-label {
  margin-right: 10px;
}
.ml-8 {
  margin-left: 8px;
}
.import-result {
  margin-top: 14px;
  line-height: 1.9;
}
</style>
