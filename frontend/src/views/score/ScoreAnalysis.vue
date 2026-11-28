<template>
  <div class="page" v-loading="loading">
    <PageHeader title="成绩分析" description="班级单科统计、总分分布、排行榜与重点关注名单">
      <div class="selectors">
        <span class="label">考试</span>
        <el-select v-model="examId" placeholder="请选择考试" style="width: 230px" @change="onExamChange">
          <el-option v-for="e in publishedExams" :key="e.id" :value="e.id" :label="`${e.examName}（${e.gradeName}）`" />
        </el-select>
        <span class="label">班级</span>
        <el-select v-model="classId" placeholder="请选择班级" style="width: 150px" @change="load">
          <el-option v-for="c in availableClasses" :key="c.id" :value="c.id" :label="c.className" />
        </el-select>
      </div>
    </PageHeader>

    <template v-if="data">
      <el-row :gutter="12" class="mb-16">
        <el-col :xs="12" :sm="6" class="mb-12"><StatCard title="参考人数" :value="data.studentCount" unit="人" icon="User" color="#3a6ff8" /></el-col>
        <el-col :xs="12" :sm="6" class="mb-12"><StatCard title="平均总分" :value="num(data.totalStat.avg)" icon="DataLine" color="#22a06b" /></el-col>
        <el-col :xs="12" :sm="6" class="mb-12"><StatCard title="最高 / 最低总分" :value="`${num(data.totalStat.max)} / ${num(data.totalStat.min)}`" icon="Trophy" color="#e6a23c" /></el-col>
        <el-col :xs="12" :sm="6" class="mb-12"><StatCard title="平均分年级名次" :value="data.classAvgRank" :unit="`/ ${data.classCountInGrade}`" icon="Flag" color="#8e6bf0" /></el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :xs="24" :lg="17">
          <div class="card">
            <div class="card-title">单科统计 <span class="sub">及格 ≥ 满分 60%，优秀 ≥ 满分 85%</span></div>
            <el-table :data="data.subjects" stripe>
              <el-table-column label="科目" prop="subjectName" width="84" />
              <el-table-column label="平均分" width="72" align="center"><template #default="{ row }"><b>{{ row.count ? num(row.avg) : '—' }}</b></template></el-table-column>
              <el-table-column label="最高" width="56" align="center"><template #default="{ row }">{{ row.count ? num(row.max) : '—' }}</template></el-table-column>
              <el-table-column label="最低" width="56" align="center"><template #default="{ row }">{{ row.count ? num(row.min) : '—' }}</template></el-table-column>
              <el-table-column label="及格率" min-width="92">
                <template #default="{ row }">
                  <el-progress v-if="row.count" :percentage="row.passRate" :stroke-width="10" :color="row.passRate >= 80 ? '#22a06b' : '#e6a23c'" />
                  <span v-else class="text-sub">—</span>
                </template>
              </el-table-column>
              <el-table-column label="优秀率" min-width="92">
                <template #default="{ row }">
                  <el-progress v-if="row.count" :percentage="row.excellentRate" :stroke-width="10" color="#3a6ff8" />
                  <span v-else class="text-sub">—</span>
                </template>
              </el-table-column>
              <el-table-column label="缺考" width="56" align="center"><template #default="{ row }">{{ row.absentCount }}</template></el-table-column>
              <el-table-column label="年级平均" width="84" align="center"><template #default="{ row }">{{ row.gradeAvg > 0 ? num(row.gradeAvg) : '—' }}</template></el-table-column>
              <el-table-column label="与年级" width="80" align="center">
                <template #default="{ row }">
                  <span v-if="row.count" :class="row.avg >= row.gradeAvg ? 'text-success' : 'text-danger'" class="bold">{{ diffText(row.avg - row.gradeAvg) }}</span>
                  <span v-else class="text-sub">—</span>
                </template>
              </el-table-column>
              <el-table-column label="年级名次" width="92" align="center"><template #default="{ row }">{{ row.avgRankInGrade ? `第 ${row.avgRankInGrade} 名` : '—' }}</template></el-table-column>
            </el-table>
          </div>
        </el-col>
        <el-col :xs="24" :lg="7">
          <div class="card">
            <div class="card-title">年级各班平均总分</div>
            <BaseChart :option="compareOption" height="330px" />
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="16" class="mt-16">
        <el-col :xs="24" :lg="14">
          <div class="card">
            <div class="card-title">总分得分率分布 <span class="sub">每 10% 一档</span></div>
            <BaseChart :option="distOption" height="300px" />
          </div>
        </el-col>
        <el-col :xs="24" :lg="10">
          <div class="card">
            <div class="card-title">成绩等级分布</div>
            <BaseChart :option="levelOption" :empty="!hasLevelData" height="300px" />
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="16" class="mt-16">
        <el-col :xs="24" :lg="12">
          <div class="card">
            <div class="card-title">班级前十</div>
            <el-table :data="data.topStudents" size="small">
              <el-table-column label="#" width="48" align="center"><template #default="{ $index }"><span class="rank" :class="'r' + $index">{{ $index + 1 }}</span></template></el-table-column>
              <el-table-column label="姓名" prop="studentName" width="90" />
              <el-table-column label="总分" width="80" align="center"><template #default="{ row }"><b>{{ num(row.totalScore) }}</b></template></el-table-column>
              <el-table-column label="班级" width="70" align="center"><template #default="{ row }">第 {{ row.classRank }} 名</template></el-table-column>
              <el-table-column label="年级" align="center"><template #default="{ row }">第 {{ row.gradeRank }} 名</template></el-table-column>
            </el-table>
          </div>
        </el-col>
        <el-col :xs="24" :lg="12">
          <div class="card">
            <div class="card-title">
              重点关注名单
              <span class="sub">总分得分率 &lt; 50% 或 3 科未及格或 2 科缺考</span>
            </div>
            <el-table :data="data.attentionStudents" size="small">
              <el-table-column label="姓名" prop="studentName" width="90" />
              <el-table-column label="总分" width="76" align="center"><template #default="{ row }">{{ num(row.totalScore) }}</template></el-table-column>
              <el-table-column label="得分率" width="76" align="center"><template #default="{ row }">{{ num(row.totalRate) }}%</template></el-table-column>
              <el-table-column label="未及格" width="64" align="center"><template #default="{ row }">{{ row.weakSubjects }} 科</template></el-table-column>
              <el-table-column label="缺考" width="56" align="center"><template #default="{ row }">{{ row.absentSubjects }} 科</template></el-table-column>
              <el-table-column label="原因" prop="reason" show-overflow-tooltip />
            </el-table>
            <div v-if="!data.attentionStudents.length" class="text-sub" style="text-align: center; padding: 20px 0">暂无需要重点关注的学生</div>
          </div>
        </el-col>
      </el-row>
    </template>
    <el-empty v-else-if="!loading" description="请选择已发布的考试与班级" :image-size="90" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { scoreApi } from '@/api'
import { num, diffText } from '@/utils/format'
import { barOption, pieOption, COLORS } from '@/utils/charts'
import { useScoreScope } from '@/composables/useScoreScope'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import BaseChart from '@/components/BaseChart.vue'

const { exams, examId, classId, init, availableClasses } = useScoreScope()
const loading = ref(false)
const data = ref(null)
const compare = ref([])

const publishedExams = computed(() => exams.value.filter((e) => e.status === 'PUBLISHED'))

onMounted(async () => {
  await init()
  if (publishedExams.value[0]) {
    examId.value = publishedExams.value[0].id
    onExamChange()
  }
})

function onExamChange() {
  classId.value = availableClasses.value[0]?.id || null
  load()
}

async function load() {
  if (!examId.value || !classId.value) return
  loading.value = true
  try {
    const [a, c] = await Promise.all([
      scoreApi.analysis({ examId: examId.value, classId: classId.value }),
      scoreApi.classCompare(examId.value)
    ])
    data.value = a
    compare.value = c || []
  } catch (e) {
    data.value = null
  } finally {
    loading.value = false
  }
}

// 年级对比：本班高亮
const compareOption = computed(() => {
  const mineIdx = compare.value.findIndex((c) => c.classId === classId.value)
  return barOption({
    names: compare.value.map((c) => c.className),
    yName: '平均总分',
    series: [
      {
        name: '平均总分',
        data: compare.value.map((c) => c.avgTotal),
        color: (params) => (params.dataIndex === mineIdx ? COLORS[0] : '#c9d6f5')
      }
    ]
  })
})

const distOption = computed(() =>
  barOption({
    names: data.value.distribution.map((b) => b.label),
    yName: '人数',
    series: [{ name: '人数', data: data.value.distribution.map((b) => b.count), color: COLORS[0] }]
  })
)

const hasLevelData = computed(() => (data.value?.levelDistribution || []).some((b) => b.count > 0))
// 后端返回 { label, count }，饼图需要 { name, value }
const levelOption = computed(() =>
  hasLevelData.value
    ? pieOption(data.value.levelDistribution.filter((b) => b.count > 0).map((b) => ({ name: b.label, value: b.count })))
    : null
)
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
.bold {
  font-weight: 600;
}
.rank {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  font-size: 12px;
  font-weight: 700;
  background: #eef1f6;
  color: var(--hsp-text-sub);
}
.rank.r0 { background: #f7b500; color: #fff; }
.rank.r1 { background: #a3adb9; color: #fff; }
.rank.r2 { background: #c98b5a; color: #fff; }
</style>
