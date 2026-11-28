<template>
  <div class="page" v-loading="loading">
    <!-- 欢迎横幅 -->
    <div class="hero">
      <div class="hero-main">
        <div class="hero-title">{{ greeting() }}，{{ store.displayName }}{{ store.isStudent ? ' 同学' : ' 家长' }}</div>
        <div class="hero-sub">
          <template v-if="store.isParent">孩子：{{ cards.studentName || '-' }}<span v-if="cards.className"> · {{ cards.className }}</span></template>
          <template v-else>{{ cards.className || '' }}</template>
          <span v-if="data?.currentTerm"> · {{ data.currentTerm }}</span>
        </div>
        <div class="hero-tags">
          <span v-if="cards.latestExamName" class="hero-tag">
            最近考试：{{ cards.latestExamName }}，总分 <b>{{ cards.latestTotal ?? '-' }}</b>，年级第 <b>{{ cards.latestGradeRank ?? '-' }}</b> 名
          </span>
        </div>
      </div>
      <div class="hero-actions">
        <el-button v-if="store.isStudent" type="primary" round @click="$router.push('/student/homework')">去完成作业</el-button>
        <el-button v-if="store.isParent" round class="hero-btn" @click="$router.push('/parent/message')">联系老师</el-button>
        <el-button round class="hero-btn" @click="$router.push(`/${store.rolePath}/notice`)">查看通知</el-button>
      </div>
    </div>

    <!-- 统计卡片 -->
    <el-row :gutter="12" class="mt-16">
      <el-col v-for="c in statCards" :key="c.title" :xs="12" :sm="8" :md="6" :lg="6" class="mb-12">
        <StatCard v-bind="c" />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="16">
        <div class="card">
          <div class="card-title">
            成绩趋势
            <span class="sub">总分 vs 班级平均（{{ trend.names.length }} 次考试）</span>
          </div>
          <BaseChart :option="trendOption" :empty="!trend.names.length" height="310px" />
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
          <div v-if="!todos.length" class="text-sub" style="text-align: center; padding: 30px 0">暂无待办</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt-16">
      <el-col :xs="24" :lg="14">
        <div class="card">
          <div class="card-title">
            单科成绩对比
            <span class="sub">{{ subjectChart.examName ? `${subjectChart.examName}：我的成绩 vs 班级平均` : '暂无已发布的考试' }}</span>
          </div>
          <BaseChart :option="subjectOption" :empty="!subjectChart.names.length" height="320px" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="10">
        <div class="card">
          <div class="card-title">
            成长档案
            <span class="sub">共 {{ cards.growthRecords || 0 }} 条记录</span>
          </div>
          <BaseChart :option="growthOption" :empty="!growth.length" height="320px" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt-16">
      <el-col :xs="24" :lg="10">
        <div class="card">
          <div class="card-title">作业完成情况</div>
          <BaseChart :option="homeworkOption" :empty="!homeworkStats.length" height="300px" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="14">
        <div class="card">
          <div class="card-title">
            最新通知
            <router-link :to="`/${store.rolePath}/notice`" class="sub">更多</router-link>
          </div>
          <div v-for="n in notices" :key="n.id" class="notice-row" @click="$router.push(`/${store.rolePath}/notice/${n.id}`)">
            <el-tag v-if="n.isTop === 1" type="danger" size="small" effect="dark" class="hide-on-mobile">置顶</el-tag>
            <DictTag :dict="NOTICE_TYPE" :value="n.noticeType" />
            <span class="notice-title ellipsis" :class="{ read: n.read }">{{ n.title }}</span>
            <span class="notice-time">{{ (n.publishTime || '').slice(0, 10) }}</span>
          </div>
          <el-empty v-if="!notices.length" description="暂无通知" :image-size="60" />
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { dashboardApi, noticeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { greeting } from '@/utils/format'
import { NOTICE_TYPE } from '@/utils/dict'
import { barOption, pieOption, radarOption } from '@/utils/charts'
import StatCard from '@/components/StatCard.vue'
import BaseChart from '@/components/BaseChart.vue'
import DictTag from '@/components/DictTag.vue'

const store = useUserStore()
const loading = ref(false)
const data = ref(null)
const notices = ref([])

const rp = computed(() => store.rolePath)
const cards = computed(() => data.value?.cards || {})
const charts = computed(() => data.value?.charts || {})
const trend = computed(() => charts.value.trend || { names: [], totals: [], classAvg: [] })
const subjectChart = computed(() => charts.value.subjectScores || { names: [], scores: [], classAvg: [] })
const growth = computed(() => charts.value.growth || [])
const homeworkStats = computed(() => (charts.value.homeworkStatus || []).filter((x) => x.value > 0))
const todos = computed(() => data.value?.todos || [])

const statCards = computed(() => {
  const c = cards.value
  const rankCard = {
    title: '最近年级排名',
    value: c.latestGradeRank ?? '-',
    unit: c.latestGradeRank ? `/ ${data.value?.latestExam?.gradeSize}` : '',
    icon: 'Trophy',
    color: '#f56c6c',
    to: `/${rp.value}/score`
  }
  if (store.isParent) {
    // 家长：8 张卡片，两行四列
    return [
      { title: '未读通知', value: c.unreadNotices ?? 0, unit: '条', icon: 'Bell', color: '#e6a23c', to: `/${rp.value}/notice` },
      { title: '未读教师留言', value: c.unreadMessages ?? 0, unit: '条', icon: 'ChatLineRound', color: '#eb2f96', to: `/${rp.value}/message` },
      { title: '待完成作业', value: (c.homeworkTodo || 0) + (c.homeworkOverdue || 0), unit: '项', icon: 'Notebook', color: '#3a6ff8', to: `/${rp.value}/homework` },
      { title: '待确认知晓', value: c.needAck ?? 0, unit: '条', icon: 'CircleCheck', color: '#13c2c2', to: `/${rp.value}/leave` },
      { title: '审批中的请假', value: c.pendingLeaves ?? 0, unit: '条', icon: 'DocumentChecked', color: '#8e6bf0', to: `/${rp.value}/leave` },
      rankCard,
      {
        title: '最近考试总分',
        value: c.latestTotal ?? '-',
        unit: c.latestTotal ? `/ ${data.value?.latestExam?.maxTotal ?? ''}` : '',
        icon: 'Medal',
        color: '#22a06b',
        to: `/${rp.value}/score`
      },
      { title: '成长记录', value: c.growthRecords ?? 0, unit: '条', icon: 'Collection', color: '#909399', to: `/${rp.value}/growth` }
    ]
  }
  // 学生：4 张卡片，一行四列
  return [
    { title: '未读通知', value: c.unreadNotices ?? 0, unit: '条', icon: 'Bell', color: '#e6a23c', to: `/${rp.value}/notice` },
    { title: '待完成作业', value: (c.homeworkTodo || 0) + (c.homeworkOverdue || 0), unit: '项', icon: 'Notebook', color: '#3a6ff8', to: `/${rp.value}/homework` },
    { title: '审批中的请假', value: c.pendingLeaves ?? 0, unit: '条', icon: 'DocumentChecked', color: '#8e6bf0', to: `/${rp.value}/leave` },
    rankCard
  ]
})

const trendOption = computed(() =>
  barOption({
    names: trend.value.names,
    yName: '总分',
    series: [
      { name: '我的总分', type: 'line', data: trend.value.totals, area: true },
      { name: '班级平均', type: 'line', data: trend.value.classAvg }
    ]
  })
)

const subjectOption = computed(() =>
  barOption({
    names: subjectChart.value.names,
    yName: '得分',
    series: [
      { name: '我的成绩', data: subjectChart.value.scores },
      { name: '班级平均', data: subjectChart.value.classAvg }
    ]
  })
)

const growthOption = computed(() => {
  if (!growth.value.length) return null
  const max = Math.max(1, ...growth.value.map((g) => g.value))
  return radarOption(
    growth.value.map((g) => ({ name: g.name, max })),
    [{ name: '成长记录', value: growth.value.map((g) => g.value) }]
  )
})

const homeworkOption = computed(() => (homeworkStats.value.length ? pieOption(homeworkStats.value) : null))

onMounted(async () => {
  loading.value = true
  try {
    const [d, n] = await Promise.all([dashboardApi.dashboard(), noticeApi.inbox({ page: 1, size: 6 })])
    data.value = d
    notices.value = n.list || []
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.hero {
  background: linear-gradient(120deg, #2b4a8f 0%, #3a6ff8 60%, #6f9bff 100%);
  border-radius: 14px;
  padding: 22px 26px;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  box-shadow: 0 8px 24px rgba(58, 111, 248, 0.25);
}
.hero-title {
  font-size: 22px;
  font-weight: 700;
}
.hero-sub {
  opacity: 0.9;
  margin-top: 6px;
}
.hero-tags {
  margin-top: 10px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.hero-tag {
  background: rgba(255, 255, 255, 0.16);
  border-radius: 14px;
  padding: 4px 12px;
  font-size: 13px;
}
.hero-tag b {
  font-size: 15px;
}
.hero-actions {
  display: flex;
  gap: 8px;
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
.notice-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 6px;
  border-bottom: 1px solid #f4f6fb;
  cursor: pointer;
}
.notice-row:hover {
  background: #f9faff;
}
.notice-title {
  flex: 1;
  font-weight: 600;
}
.notice-title.read {
  font-weight: normal;
  color: var(--hsp-text-sub);
}
.notice-time {
  color: var(--hsp-text-sub);
  font-size: 12px;
}
</style>
