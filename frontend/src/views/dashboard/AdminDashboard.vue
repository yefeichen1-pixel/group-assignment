<template>
  <div class="page" v-loading="loading">
    <div class="hero">
      <div class="hero-main">
        <div class="hero-title">{{ greeting() }}，{{ store.displayName }}</div>
        <div class="hero-sub">学校管理端 · 平台运行概况<span v-if="data?.currentTerm"> · {{ data.currentTerm }}</span></div>
      </div>
      <div class="hero-actions">
        <el-button type="primary" round @click="$router.push('/admin/notice-manage')">发布通知</el-button>
        <el-button round class="hero-btn" @click="$router.push('/admin/users')">账号管理</el-button>
        <el-button round class="hero-btn" @click="$router.push('/admin/exam')">考试管理</el-button>
      </div>
    </div>

    <el-row :gutter="12" class="mt-16">
      <el-col v-for="c in statCards" :key="c.title" :xs="12" :sm="8" :lg="6" class="mb-12">
        <StatCard v-bind="c" />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="8">
        <div class="card todo-card">
          <div class="card-title">待办事项</div>
          <div v-for="t in todos" :key="t.title" class="todo" @click="$router.push(t.link)">
            <span class="todo-dot" :class="{ on: t.count > 0 }"></span>
            <span class="todo-title ellipsis">{{ t.title }}</span>
            <span class="todo-count" :class="{ danger: t.count > 0 }">{{ t.count > 0 ? t.count : '已完成' }}</span>
            <el-icon class="todo-arrow"><ArrowRight /></el-icon>
          </div>
          <div class="quick">
            <div class="quick-title">快捷入口</div>
            <div class="quick-grid">
              <div v-for="q in quickLinks" :key="q.path" class="quick-item" @click="goQuick(q)">
                <el-icon :size="20" :color="q.color"><component :is="q.icon" /></el-icon>
                <span>{{ q.title }}</span>
              </div>
            </div>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :lg="16">
        <div class="card">
          <div class="card-title">近 7 天登录情况</div>
          <BaseChart :option="loginOption" height="200px" />
        </div>
        <div class="card">
          <div class="card-title">
            各班平均总分
            <span class="sub">{{ classAvg.examName || '暂无已发布的考试' }}</span>
          </div>
          <BaseChart :option="classAvgOption" :empty="!classAvg.names || !classAvg.names.length" height="240px" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt-16">
      <el-col :xs="24" :lg="8">
        <div class="card">
          <div class="card-title">各班学生人数</div>
          <BaseChart :option="studentOption" height="280px" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="8">
        <div class="card">
          <div class="card-title">已发布通知类型分布</div>
          <BaseChart :option="noticeOption" :empty="!noticeTypes.length" height="280px" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="8">
        <div class="card">
          <div class="card-title">请假类型分布</div>
          <BaseChart :option="leaveOption" :empty="!leaveTypes.length" height="280px" />
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { dashboardApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { greeting } from '@/utils/format'
import { barOption, pieOption, COLORS } from '@/utils/charts'
import StatCard from '@/components/StatCard.vue'
import BaseChart from '@/components/BaseChart.vue'

const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const data = ref(null)

const cards = computed(() => data.value?.cards || {})
const charts = computed(() => data.value?.charts || {})
const classAvg = computed(() => charts.value.classAvgTotal || {})
const students = computed(() => charts.value.classStudents || { names: [], values: [] })
const noticeTypes = computed(() => charts.value.noticeTypes || [])
const leaveTypes = computed(() => (charts.value.leaveTypes || []).filter((x) => x.value > 0))
const logins = computed(() => charts.value.logins || { names: [], values: [] })
const todos = computed(() => data.value?.todos || [])

const statCards = computed(() => [
  { title: '教师', value: cards.value.teachers ?? 0, unit: '人', icon: 'Avatar', color: '#3a6ff8', to: '/admin/users?role=TEACHER' },
  { title: '学生', value: cards.value.students ?? 0, unit: '人', icon: 'Reading', color: '#22a06b', to: '/admin/users?role=STUDENT' },
  { title: '家长', value: cards.value.parents ?? 0, unit: '人', icon: 'UserFilled', color: '#e6a23c', to: '/admin/users?role=PARENT' },
  { title: '班级', value: cards.value.classes ?? 0, unit: '个', icon: 'School', color: '#13c2c2', to: '/admin/classes' },
  { title: '已发布通知', value: cards.value.notices ?? 0, unit: '条', icon: 'Bell', color: '#8e6bf0', to: '/admin/notice-manage' },
  { title: '待学校审批请假', value: cards.value.pendingLeaveSchool ?? 0, unit: '条', icon: 'DocumentChecked', color: '#f56c6c', to: '/admin/leave?status=PENDING_SCHOOL' },
  { title: '待班主任审批', value: cards.value.pendingLeaveTeacher ?? 0, unit: '条', icon: 'Clock', color: '#e6a23c', to: '/admin/leave?status=PENDING_TEACHER' },
  { title: '待批改作业', value: cards.value.pendingReviews ?? 0, unit: '份', icon: 'EditPen', color: '#eb2f96', to: '/admin/homework' }
])

const quickLinks = [
  { title: '账号管理', path: '/admin/users', icon: 'User', color: '#3a6ff8' },
  { title: '班级管理', path: '/admin/classes', icon: 'School', color: '#22a06b' },
  { title: '任课安排', path: '/admin/base?tab=teaching', icon: 'Operation', color: '#e6a23c' },
  { title: '考试管理', path: '/admin/exam', icon: 'Tickets', color: '#f56c6c' },
  { title: '操作日志', path: '/admin/logs', icon: 'List', color: '#8e6bf0' },
  { title: '接口文档', path: '/swagger-ui.html', icon: 'Document', color: '#13c2c2', external: true }
]

function goQuick(q) {
  if (q.external) window.open(q.path, '_blank')
  else router.push(q.path)
}

const loginOption = computed(() =>
  barOption({
    names: logins.value.names,
    yName: '登录次数',
    series: [{ name: '登录次数', type: 'line', data: logins.value.values, area: true }]
  })
)

const classAvgOption = computed(() => {
  if (!classAvg.value.names) return null
  return barOption({
    names: classAvg.value.names,
    yName: '平均总分',
    series: [{ name: '平均总分', data: classAvg.value.values, color: COLORS[0] }]
  })
})

const studentOption = computed(() =>
  barOption({
    names: students.value.names,
    yName: '人数',
    series: [{ name: '学生人数', data: students.value.values, color: COLORS[3] }]
  })
)

const noticeOption = computed(() => (noticeTypes.value.length ? pieOption(noticeTypes.value) : null))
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
  background: linear-gradient(120deg, #3b2a7a 0%, #6a46d8 60%, #9d7ff5 100%);
  border-radius: 14px;
  padding: 22px 26px;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  box-shadow: 0 8px 24px rgba(106, 70, 216, 0.25);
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
.quick {
  margin-top: 14px;
}
.quick-title {
  font-weight: 600;
  margin-bottom: 10px;
}
.quick-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.quick-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 12px 4px;
  border-radius: 10px;
  background: #f7f9fc;
  cursor: pointer;
  font-size: 12px;
  transition: all 0.15s;
}
.quick-item:hover {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}
</style>
