<template>
  <div class="page" v-loading="loading">
    <PageHeader
      :title="store.isParent ? '孩子成绩' : '我的成绩'"
      :description="store.isParent ? `${store.childName} · ${store.user?.className || ''}` : store.user?.className || ''"
    >
      <el-radio-group v-if="exams.length" v-model="examId" @change="loadReport">
        <el-radio-button v-for="e in exams" :key="e.exam.id" :value="e.exam.id">{{ e.exam.examName }}</el-radio-button>
      </el-radio-group>
    </PageHeader>

    <el-empty v-if="!loading && !exams.length" description="暂无已发布的考试成绩，请等待学校发布" />

    <template v-if="current">
      <el-row :gutter="12">
        <el-col :xs="12" :sm="6" class="mb-12">
          <StatCard title="总分" :value="num(current.totalScore)" :unit="current.totalScore ? `/ ${num(current.maxTotal)}` : ''" icon="Medal" color="#3a6ff8" />
        </el-col>
        <el-col :xs="12" :sm="6" class="mb-12">
          <StatCard title="班级排名" :value="current.classRank ?? '-'" :unit="current.classRank ? `/ ${current.classSize}` : ''" icon="User" color="#22a06b" />
        </el-col>
        <el-col :xs="12" :sm="6" class="mb-12">
          <StatCard title="年级排名" :value="current.gradeRank ?? '-'" :unit="current.gradeRank ? `/ ${current.gradeSize}` : ''" icon="Trophy" color="#e6a23c" />
        </el-col>
        <el-col :xs="12" :sm="6" class="mb-12">
          <StatCard title="总分得分率" :value="num(current.totalRate)" unit="%" icon="DataLine" color="#8e6bf0" />
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :xs="24" :lg="14">
          <div class="card">
            <div class="card-title">
              单科成绩明细
              <span class="sub">{{ current.exam.examName }} · {{ current.exam.examDate }}</span>
            </div>
            <el-table :data="current.subjects" stripe>
              <el-table-column label="科目" prop="subjectName" width="80" />
              <el-table-column label="满分" width="56" align="center">
                <template #default="{ row }">{{ num(row.fullScore) }}</template>
              </el-table-column>
              <el-table-column label="得分" width="72" align="center">
                <template #default="{ row }">
                  <b v-if="!row.absent" :class="rateClass(row.scoreRate)" class="score">{{ num(row.score) }}</b>
                  <el-tag v-else type="info" size="small">{{ row.remark }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="得分率" min-width="92">
                <template #default="{ row }">
                  <el-progress v-if="!row.absent" :percentage="row.scoreRate" :stroke-width="10" :color="progressColor(row.scoreRate)" />
                  <span v-else class="text-sub">—</span>
                </template>
              </el-table-column>
              <el-table-column label="班级排名" width="78" align="center">
                <template #default="{ row }">{{ row.classRank ?? '—' }}</template>
              </el-table-column>
              <el-table-column label="年级排名" width="78" align="center">
                <template #default="{ row }">{{ row.gradeRank ?? '—' }}</template>
              </el-table-column>
              <el-table-column label="班级平均" width="74" align="center">
                <template #default="{ row }">{{ num(row.classAvg) }}</template>
              </el-table-column>
              <el-table-column label="与班级平均" width="96" align="center">
                <template #default="{ row }">
                  <span v-if="!row.absent" :class="diffClass(row.score - row.classAvg)" class="diff">{{ diffText(row.score - row.classAvg) }}</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-col>
        <el-col :xs="24" :lg="10">
          <div class="card">
            <div class="card-title">单科对比 <span class="sub">我的成绩 vs 班级平均</span></div>
            <BaseChart :option="subjectOption" height="440px" />
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="16" class="mt-16">
        <el-col :xs="24" :lg="14">
          <div class="card">
            <div class="card-title">成绩趋势 <span class="sub">总分与班级平均</span></div>
            <BaseChart :option="trendOption" height="300px" />
          </div>
        </el-col>
        <el-col :xs="24" :lg="10">
          <div class="card">
            <div class="card-title">年级排名变化 <span class="sub">折线越靠上名次越靠前</span></div>
            <BaseChart :option="rankOption" height="300px" />
          </div>
        </el-col>
      </el-row>

      <!-- 学情报告 -->
      <div v-if="report" class="card mt-16">
        <div class="card-title">
          <span class="report-title"><el-icon><DataAnalysis /></el-icon>学情分析报告</span>
          <span class="sub">平台根据成绩、排名及其变化自动生成</span>
        </div>
        <div class="report-head">
          <el-tag :type="levelType(report.level)" size="large" effect="dark" round>{{ report.level }}</el-tag>
          <span class="text-sub">{{ rankChangeText }}</span>
        </div>
        <p v-for="(p, i) in report.paragraphs" :key="i" class="paragraph">{{ p }}</p>
        <el-row :gutter="12" class="mt-16">
          <el-col :xs="24" :md="12">
            <div class="report-block good">
              <div class="block-title">优势学科</div>
              <template v-if="report.strengths.length">
                <el-tag v-for="s in report.strengths" :key="s" type="success" effect="plain" class="mr-8 mb-8">{{ s }}</el-tag>
              </template>
              <span v-else class="text-sub">暂无明显优势学科</span>
            </div>
          </el-col>
          <el-col :xs="24" :md="12">
            <div class="report-block bad">
              <div class="block-title">待提升学科</div>
              <template v-if="report.weaknesses.length">
                <el-tag v-for="s in report.weaknesses" :key="s" type="danger" effect="plain" class="mr-8 mb-8">{{ s }}</el-tag>
              </template>
              <span v-else class="text-sub">各科发展均衡</span>
            </div>
          </el-col>
        </el-row>
        <div class="suggestions">
          <div class="block-title">学习建议</div>
          <ul>
            <li v-for="s in report.suggestions" :key="s">{{ s }}</li>
          </ul>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { scoreApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { num, diffText } from '@/utils/format'
import { barOption } from '@/utils/charts'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import BaseChart from '@/components/BaseChart.vue'

const route = useRoute()
const store = useUserStore()

const loading = ref(false)
const exams = ref([])
const examId = ref(null)
const trend = ref([])
const report = ref(null)

const current = computed(() => exams.value.find((e) => e.exam.id === examId.value) || null)
const subjectNames = computed(() => current.value?.subjects.map((s) => s.subjectName) || [])

const subjectOption = computed(() =>
  barOption({
    names: subjectNames.value,
    yName: '得分',
    series: [
      { name: '我的成绩', data: current.value?.subjects.map((s) => (s.absent ? 0 : Number(s.score))) || [] },
      { name: '班级平均', data: current.value?.subjects.map((s) => Number(s.classAvg || 0)) || [] }
    ]
  })
)

const trendOption = computed(() =>
  barOption({
    names: trend.value.map((t) => t.examName),
    yName: '总分',
    series: [
      { name: '我的总分', type: 'line', data: trend.value.map((t) => Number(t.totalScore || 0)), area: true },
      { name: '班级平均', type: 'line', data: trend.value.map((t) => Number(t.classAvgTotal || 0)) }
    ]
  })
)

// 排名图：折线 + y 轴反向，折线越靠上名次越靠前
const rankOption = computed(() => {
  const option = barOption({
    names: trend.value.map((t) => t.examName),
    series: [{ name: '年级排名', type: 'line', data: trend.value.map((t) => t.gradeRank || null), color: '#e6a23c' }]
  })
  option.yAxis = { ...option.yAxis, inverse: true, min: 1, minInterval: 1, scale: true }
  option.series[0].symbolSize = 10
  option.series[0].lineStyle = { width: 3 }
  option.series[0].label = { show: true, position: 'top', formatter: '第{c}名', color: '#b9781f', fontWeight: 600 }
  option.tooltip.formatter = (params) => {
    const p = params[0]
    const t = trend.value[p.dataIndex]
    return `${p.name}<br/>年级排名：第 ${t.gradeRank} 名 / ${current.value?.gradeSize ?? ''}<br/>班级排名：第 ${t.classRank} 名`
  }
  return option
})

const rankChangeText = computed(() => {
  if (!report.value) return ''
  if (!report.value.previousExamName) return '本次为首次发布的考试，暂无历史对比'
  if (report.value.rankChange === null || report.value.rankChange === undefined) return `上次考试「${report.value.previousExamName}」无成绩记录`
  const c = report.value.rankChange
  if (c > 0) return `较上次考试「${report.value.previousExamName}」年级排名上升 ${c} 名`
  if (c < 0) return `较上次考试「${report.value.previousExamName}」年级排名下降 ${-c} 名`
  return '较上次考试年级排名持平'
})

onMounted(async () => {
  loading.value = true
  try {
    const [list, t] = await Promise.all([scoreApi.myExams(), scoreApi.trend({})])
    exams.value = list || []
    trend.value = t || []
    const wanted = Number(route.query.examId)
    const target = exams.value.find((e) => e.exam.id === wanted) || exams.value[0]
    examId.value = target ? target.exam.id : null
    await loadReport()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    loading.value = false
  }
})

async function loadReport() {
  if (!examId.value) return
  try {
    report.value = await scoreApi.report({ examId: examId.value })
  } catch (e) {
    report.value = null
  }
}

function progressColor(rate) {
  if (rate >= 85) return '#22a06b'
  if (rate >= 60) return '#3a6ff8'
  if (rate >= 50) return '#e6a23c'
  return '#f56c6c'
}

function rateClass(rate) {
  return rate >= 60 ? 'text-success' : 'text-danger'
}

function diffClass(diff) {
  return diff > 0 ? 'text-success' : diff < 0 ? 'text-danger' : ''
}

function levelType(level) {
  if (level === '优秀') return 'success'
  if (level === '良好') return 'primary'
  if (level === '中等') return 'warning'
  return 'danger'
}
</script>

<style scoped>
.score {
  font-size: 15px;
}
.diff {
  font-weight: 600;
}
.report-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.report-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 12px;
}
.paragraph {
  line-height: 1.9;
  margin: 6px 0;
  text-indent: 0;
}
.report-block {
  border-radius: 10px;
  padding: 14px 16px;
  height: 100%;
}
.report-block.good {
  background: #f0faf5;
  border: 1px solid #d7f0e4;
}
.report-block.bad {
  background: #fef6f6;
  border: 1px solid #fbdcdc;
}
.block-title {
  font-weight: 600;
  margin-bottom: 10px;
}
.suggestions {
  margin-top: 16px;
  background: #f7f9fc;
  border-radius: 10px;
  padding: 14px 16px;
}
.suggestions ul {
  margin: 0;
  padding-left: 20px;
  line-height: 2;
}
.mr-8 {
  margin-right: 8px;
}
.mb-8 {
  margin-bottom: 8px;
}
</style>
