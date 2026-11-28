<template>
  <div class="page">
    <PageHeader title="成绩查询" description="查看已发布考试的班级全科成绩表">
      <el-button icon="Download" :disabled="!canQuery" @click="exportExcel">导出 Excel</el-button>
    </PageHeader>

    <div class="card">
      <div class="selectors">
        <span class="label">考试</span>
        <el-select v-model="examId" placeholder="请选择考试" style="width: 230px" @change="onExamChange">
          <el-option v-for="e in publishedExams" :key="e.id" :value="e.id" :label="`${e.examName}（${e.gradeName}）`" />
        </el-select>
        <span class="label">班级</span>
        <el-select v-model="classId" placeholder="请选择班级" style="width: 150px" @change="search">
          <el-option v-for="c in availableClasses" :key="c.id" :value="c.id" :label="c.className" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="姓名 / 学号" clearable style="width: 180px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>
    </div>

    <div class="card table-card" v-loading="loading">
      <div class="card-title">
        <span>{{ examName }} · 成绩表</span>
        <span class="sub">共 {{ total }} 人</span>
      </div>
      <el-table :data="list" :empty-text="'暂无成绩数据'" stripe border show-summary :summary-method="summary" :cell-class-name="cellClass">
        <el-table-column label="学号" prop="studentNo" width="110" fixed />
        <el-table-column label="姓名" prop="studentName" width="96" fixed />
        <el-table-column v-for="s in subjectColumns" :key="s.id" :label="s.name" width="78" align="center">
          <template #default="{ row }">
            <template v-if="row.subjects[s.index] && !row.subjects[s.index].absent">{{ num(row.subjects[s.index].score) }}</template>
            <span v-else-if="row.subjects[s.index]" class="text-sub">{{ row.subjects[s.index].remark || '缺考' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="总分" width="84" align="center">
          <template #default="{ row }"><b>{{ num(row.totalScore) }}</b></template>
        </el-table-column>
        <el-table-column label="班级排名" width="92" align="center">
          <template #default="{ row }">{{ row.classRank ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="年级排名" width="92" align="center">
          <template #default="{ row }">{{ row.gradeRank ?? '—' }}</template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>
    <el-empty v-if="!loading && !canQuery" description="请先选择已发布的考试与班级" :image-size="90" />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { scoreApi } from '@/api'
import { num } from '@/utils/format'
import { useScoreScope } from '@/composables/useScoreScope'
import PageHeader from '@/components/PageHeader.vue'

const { exams, examId, classId, init, currentExam, availableClasses } = useScoreScope()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 50, keyword: '' })

const publishedExams = computed(() => exams.value.filter((e) => e.status === 'PUBLISHED'))
const canQuery = computed(() => !!(examId.value && classId.value))
const examName = computed(() => currentExam.value?.examName || '')
/** 动态科目列：以第一条成绩的科目顺序为准 */
const subjectColumns = computed(() => {
  const first = list.value[0]?.subjects || []
  return first.map((s, index) => ({ id: s.subjectId, name: s.subjectName, index }))
})

onMounted(async () => {
  await init()
  if (publishedExams.value[0]) {
    examId.value = publishedExams.value[0].id
    onExamChange()
  }
})

function onExamChange() {
  classId.value = availableClasses.value[0]?.id || null
  search()
}

async function load() {
  if (!canQuery.value) return
  loading.value = true
  try {
    const data = await scoreApi.classScores({
      examId: examId.value,
      classId: classId.value,
      keyword: query.keyword || undefined,
      page: query.page,
      size: query.size
    })
    list.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    list.value = []
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

// 表尾：各科平均分与总分平均分（列顺序：学号、姓名、各科、总分、班级排名、年级排名）
function summary({ columns, data }) {
  const n = subjectColumns.value.length
  return columns.map((col, index) => {
    if (index === 1) return '平均分'
    if (index >= 2 && index < 2 + n) {
      const values = data.map((r) => r.subjects[index - 2]?.score).filter((v) => v !== null && v !== undefined)
      return avg(values)
    }
    if (index === 2 + n) return avg(data.map((r) => r.totalScore))
    return ''
  })
}

function avg(values) {
  if (!values.length) return ''
  const a = values.reduce((s, v) => s + Number(v), 0) / values.length
  return num(a.toFixed(1))
}

// 低于及格线（60%）的单元格标红
function cellClass({ row, column, columnIndex }) {
  const si = columnIndex - 2
  if (si < 0 || si >= subjectColumns.value.length) return ''
  const s = row.subjects[si]
  if (!s || s.absent) return ''
  return Number(s.score) < Number(s.fullScore) * 0.6 ? 'cell-fail' : ''
}

async function exportExcel() {
  const cls = availableClasses.value.find((c) => c.id === classId.value)
  await scoreApi.exportClass({ examId: examId.value, classId: classId.value }, `${examName.value}-${cls?.className || ''}-成绩表.xlsx`)
}
</script>

<style scoped>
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
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
:deep(.cell-fail) {
  color: var(--el-color-danger);
  font-weight: 600;
}
</style>
