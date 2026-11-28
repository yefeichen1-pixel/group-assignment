<template>
  <div class="page" v-loading="loading">
    <div class="hero">
      <div class="hero-main">
        <div class="hero-title">{{ greeting() }}，{{ store.displayName }} 老师</div>
        <div class="hero-sub">
          班主任班级 {{ cards.headClassCount ?? 0 }} 个 · 任教班级 {{ cards.classCount ?? 0 }} 个 · 学生 {{ cards.studentCount ?? 0 }} 人
          <span v-if="data?.currentTerm"> · {{ data.currentTerm }}</span>
        </div>
      </div>
      <div class="hero-actions">
        <el-button type="primary" round @click="$router.push('/teacher/notice-manage')">发布通知</el-button>
        <el-button round class="hero-btn" @click="$router.push('/teacher/homework')">布置作业</el-button>
        <el-button round class="hero-btn" @click="$router.push('/teacher/score-entry')">录入成绩</el-button>
      </div>
    </div>

    <el-row :gutter="12" class="mt-16">
      <el-col v-for="c in statCards" :key="c.title" :xs="12" :sm="8" :lg="4" class="mb-12">
        <StatCard v-bind="c" />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="16">
        <div class="card">
          <div class="card-title">
            班级平均总分
            <span class="sub">{{ classAvg.examName ? `${classAvg.examName}：我任教的班级 vs 年级平均` : '暂无已发布的考试' }}</span>
          </div>
          <BaseChart :option="classAvgOption" :empty="!classAvg.names || !classAvg.names.length" height="310px" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="8">
        <div class="card todo-card">
          <div class="card-title">待办事项</div>
          <div v-for="t in todos" :key="t.title" class="todo" @click="$router.push(t.link)">
            <span class="todo-dot" :class="{ on: t.count > 0 }"></span>
            <span class="todo-title ellipsis">{{ t.title }}</span>
            <span class="todo-count" :class="{ danger: t.count > 0 }">{{ t.count > 0 ? t.count : '已完成' }}</span>
            <el-icon class="todo-arrow"><ArrowRight /></el-icon>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt-16">
      <el-col :xs="24" :lg="14">
        <div class="card">
          <div class="card-title">作业提交情况 <span class="sub">最近布置的作业（人数）</span></div>
          <BaseChart :option="homeworkOption" :empty="!homework.names.length" height="320px" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="10">
        <div class="card">
          <div class="card-title">所带班级请假类型分布</div>
          <BaseChart :option="leaveOption" :empty="!leaveTypes.length" height="320px" />
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { dashboardApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { greeting } from '@/utils/format'
import { barOption, pieOption, COLORS } from '@/utils/charts'
import StatCard from '@/components/StatCard.vue'
import BaseChart from '@/components/BaseChart.vue'

const store = useUserStore()
const loading = ref(false)
const data = ref(null)

const cards = computed(() => data.value?.cards || {})
const charts = computed(() => data.value?.charts || {})
const classAvg = computed(() => charts.value.classAvgTotal || {})
const homework = computed(() => charts.value.homework || { names: [], submitted: [], unsubmitted: [] })
const leaveTypes = computed(() => (charts.value.leaveTypes || []).filter((x) => x.value > 0))
const todos = computed(() => data.value?.todos || [])

const statCards = computed(() => [
  { title: '任教班级', value: cards.value.classCount ?? 0, unit: '个', icon: 'School', color: '#3a6ff8' },
  { title: '学生人数', value: cards.value.studentCount ?? 0, unit: '人', icon: 'User', color: '#13c2c2' },
  { title: '待我审批请假', value: cards.value.pendingLeaves ?? 0, unit: '条', icon: 'DocumentChecked', color: '#e6a23c', to: '/teacher/leave?status=PENDING_TEACHER' },
  { title: '待批改作业', value: cards.value.pendingReviews ?? 0, unit: '份', icon: 'EditPen', color: '#f56c6c', to: '/teacher/homework' },
  { title: '未读家长留言', value: cards.value.unreadMessages ?? 0, unit: '条', icon: 'ChatLineRound', color: '#8e6bf0', to: '/teacher/message' },
  { title: '未读通知', value: cards.value.unreadNotices ?? 0, unit: '条', icon: 'Bell', color: '#22a06b', to: '/teacher/notice' }
])

const classAvgOption = computed(() => {
  if (!classAvg.value.names) return null
  const names = classAvg.value.names
  const last = names.length - 1
  return barOption({
    names,
    yName: '平均总分',
    series: [
      {
        name: '平均总分',
        data: classAvg.value.values,
        // 最后一个为年级平均，用对比色突出显示
        color: (params) => (params.dataIndex === last ? '#e6a23c' : COLORS[0])
      }
    ]
  })
})

const homeworkOption = computed(() =>
  homework.value.names.length
    ? barOption({
        names: homework.value.names,
        yName: '人数',
        stacked: true,
        series: [
          { name: '已提交', data: homework.value.submitted },
          { name: '未提交', data: homework.value.unsubmitted }
        ]
      })
    : null
)

const leaveOption = computed(() => (leaveTypes.value.length ? pieOption(leaveTypes.value) : null))

onMounted(async () => {
  loading.value = true
  try {
    data.value = await dashboardApi.dashboard()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.hero {
  background: linear-gradient(120deg, #1f6f54 0%, #22a06b 60%, #5fd0a2 100%);
  border-radius: 14px;
  padding: 22px 26px;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  box-shadow: 0 8px 24px rgba(34, 160, 107, 0.25);
}
.hero-title {
  font-size: 22px;
  font-weight: 700;
}
.hero-sub {
  opacity: 0.92;
  margin-top: 6px;
}
.hero-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.hero-btn {
  background: rgba(255, 255, 255, 0.14);
  border-color: rgba(255, 255, 255, 0.5);
  color: #fff;
}
.hero-btn:hover {
  background: rgba(255, 255, 255, 0.26);
  color: #fff;
}
.todo-card {
  height: 100%;
}
.todo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 8px;
  border-bottom: 1px solid #f4f6fb;
  cursor: pointer;
}
.todo:hover {
  background: #f9faff;
}
.todo-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #c9d1de;
  flex-shrink: 0;
}
.todo-dot.on {
  background: var(--el-color-danger);
}
.todo-title {
  flex: 1;
}
.todo-count {
  font-size: 12px;
  color: var(--hsp-text-sub);
}
.todo-count.danger {
  color: #fff;
  background: var(--el-color-danger);
  border-radius: 10px;
  padding: 1px 8px;
  font-weight: 600;
}
.todo-arrow {
  color: #c9d1de;
}
</style>
