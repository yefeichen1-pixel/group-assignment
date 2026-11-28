<template>
  <div class="page">
    <PageHeader
      :title="store.isAdmin ? '请假管理' : '请假审批'"
      :description="store.isAdmin ? '审批长期请假，掌握全校请假情况，记录可导出留档' : '审批本班学生的请假申请；超过 72 小时的请假同意后转学校审批'"
    >
      <el-button icon="Download" @click="exportExcel">导出 Excel</el-button>
    </PageHeader>

    <el-row :gutter="12" class="mb-16">
      <el-col v-for="c in statCards" :key="c.title" :xs="12" :sm="6" class="mb-12">
        <StatCard v-bind="c" />
      </el-col>
    </el-row>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.status" @change="search">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button v-for="(v, k) in LEAVE_STATUS" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
        <el-select v-model="query.leaveType" placeholder="全部类型" clearable style="width: 120px" @change="search">
          <el-option v-for="(v, k) in LEAVE_TYPE" :key="k" :value="k" :label="v.label" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 260px"
          @change="onDateChange"
        />
        <el-input v-model="query.keyword" placeholder="学生姓名 / 学号" clearable style="width: 170px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>

      <el-table :data="list" :empty-text="'暂无请假记录'" v-loading="loading" class="clickable-rows" @row-click="openDetail">
        <el-table-column label="学生" width="130">
          <template #default="{ row }">
            <div>{{ row.studentName }}</div>
            <div class="text-sub">{{ row.className }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="80">
          <template #default="{ row }"><DictTag :dict="LEAVE_TYPE" :value="row.leaveType" /></template>
        </el-table-column>
        <el-table-column label="请假时间" width="275">
          <template #default="{ row }">
            <div>{{ row.startTime }} ~</div>
            <div class="text-sub">{{ row.endTime }}（{{ row.durationText }}）</div>
          </template>
        </el-table-column>
        <el-table-column label="事由" prop="reason" min-width="160" show-overflow-tooltip />
        <el-table-column label="申请人" width="128">
          <template #default="{ row }">
            <span class="nowrap">{{ row.applicantName }}<span class="text-sub">（{{ row.applicantRole === 'PARENT' ? '家长' : '学生' }}）</span></span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="122">
          <template #default="{ row }"><DictTag :dict="LEAVE_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="提交时间" prop="createdTime" width="150" />
        <el-table-column label="操作" width="132" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canAct(row)" link type="primary" icon="Check" @click.stop="openApprove(row)">审批</el-button>
            <el-button link icon="View" @click.stop="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>

    <!-- 审批 -->
    <el-dialog v-model="approveVisible" title="请假审批" width="560px" destroy-on-close :close-on-click-modal="false">
      <template v-if="target">
        <el-descriptions :column="2" border size="small" class="mb-16">
          <el-descriptions-item label="学生">{{ target.studentName }}</el-descriptions-item>
          <el-descriptions-item label="班级">{{ target.className }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ target.leaveTypeText }}</el-descriptions-item>
          <el-descriptions-item label="时长">{{ target.durationText }}</el-descriptions-item>
          <el-descriptions-item label="开始">{{ target.startTime }}</el-descriptions-item>
          <el-descriptions-item label="结束">{{ target.endTime }}</el-descriptions-item>
          <el-descriptions-item label="事由" :span="2"><div class="pre-wrap">{{ target.reason }}</div></el-descriptions-item>
        </el-descriptions>
        <el-radio-group v-model="decision" class="mb-12">
          <el-radio-button value="approve">同意</el-radio-button>
          <el-radio-button value="reject">驳回</el-radio-button>
        </el-radio-group>
        <el-alert
          v-if="decision === 'approve' && target.status === 'PENDING_TEACHER' && target.durationHours > 72"
          type="info"
          show-icon
          :closable="false"
          title="该请假超过 72 小时，班主任同意后将转交学校（教务处）审批"
          class="mb-12"
        />
        <el-input v-model="comment" type="textarea" :rows="3" maxlength="500" show-word-limit :placeholder="decision === 'reject' ? '驳回时必须填写审批意见（必填）' : '审批意见（选填）'" />
      </template>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button :type="decision === 'approve' ? 'primary' : 'danger'" :loading="approving" @click="submitDecision">
          {{ decision === 'approve' ? '确认同意' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" title="请假详情" size="520px">
      <template v-if="detail">
        <div class="flex-between">
          <DictTag :dict="LEAVE_STATUS" :value="detail.status" />
          <span class="text-sub">{{ detail.leaveNo }}</span>
        </div>
        <el-descriptions :column="1" border class="mt-16">
          <el-descriptions-item label="学生">{{ detail.studentName }}<span v-if="detail.className"> · {{ detail.className }}</span></el-descriptions-item>
          <el-descriptions-item label="申请人">{{ detail.applicantName }}</el-descriptions-item>
          <el-descriptions-item label="请假时间">{{ detail.startTime }} ~ {{ detail.endTime }}</el-descriptions-item>
          <el-descriptions-item label="请假事由"><div class="pre-wrap">{{ detail.reason }}</div></el-descriptions-item>
          <el-descriptions-item label="证明材料">
            <AttachmentList v-if="detail.attachments && detail.attachments.length" :files="detail.attachments" />
            <span v-else class="text-sub">无</span>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.parentAckTime" label="家长确认">{{ detail.parentAckTime }}</el-descriptions-item>
        </el-descriptions>
        <div class="flow-title">审批流程</div>
        <el-timeline>
          <el-timeline-item v-for="a in detail.approvals" :key="a.id" :type="timelineType(a.action)" :timestamp="a.approveTime" placement="top">
            <div class="flow-action">{{ stepName(a) }}</div>
            <div class="text-sub">{{ a.approverName }}<span v-if="a.comment">：{{ a.comment }}</span></div>
          </el-timeline-item>
        </el-timeline>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { leaveApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { LEAVE_TYPE, LEAVE_STATUS } from '@/utils/dict'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import DictTag from '@/components/DictTag.vue'
import AttachmentList from '@/components/AttachmentList.vue'

const route = useRoute()
const store = useUserStore()

const { list, total, loading, query, load, search } = usePaging(
  (q) =>
    leaveApi.page({
      page: q.page,
      size: q.size,
      status: q.status || undefined,
      leaveType: q.leaveType || undefined,
      keyword: q.keyword || undefined,
      startDate: q.startDate || undefined,
      endDate: q.endDate || undefined
    }),
  { status: '', leaveType: '', keyword: '', startDate: '', endDate: '' }
)

const stats = reactive({ pendingTeacher: 0, pendingSchool: 0, approved: 0, rejected: 0, withdrawn: 0 })
const dateRange = ref([])

const statCards = reactive([
  { title: '待班主任审批', value: 0, unit: '条', icon: 'Clock', color: '#e6a23c', to: '' },
  { title: '待学校审批', value: 0, unit: '条', icon: 'OfficeBuilding', color: '#f56c6c', to: '' },
  { title: '已通过', value: 0, unit: '条', icon: 'CircleCheck', color: '#22a06b', to: '' },
  { title: '已驳回 / 已撤回', value: '-', unit: '条', icon: 'CircleClose', color: '#909399', to: '' }
])

onMounted(async () => {
  if (route.query.status) query.status = String(route.query.status)
  await Promise.all([load(), loadStats()])
  if (route.query.id) {
    try {
      detail.value = await leaveApi.detail(route.query.id)
      detailVisible.value = true
    } catch (e) {
      // 错误提示已统一处理
    }
  }
})

async function loadStats() {
  try {
    const s = await leaveApi.stats()
    Object.assign(stats, s)
    statCards[0].value = s.pendingTeacher
    statCards[1].value = s.pendingSchool
    statCards[2].value = s.approved
    statCards[3].value = `${s.rejected} / ${s.withdrawn}`
  } catch (e) {
    // 忽略
  }
}

function onDateChange(val) {
  query.startDate = val?.[0] || ''
  query.endDate = val?.[1] || ''
  search()
}

/** 教师只能审批班主任环节；管理员可审批两个环节 */
function canAct(row) {
  if (store.isAdmin) return row.status === 'PENDING_TEACHER' || row.status === 'PENDING_SCHOOL'
  return row.status === 'PENDING_TEACHER'
}

// ------------------------------ 审批 ------------------------------
const approveVisible = ref(false)
const approving = ref(false)
const target = ref(null)
const decision = ref('approve')
const comment = ref('')

function openApprove(row) {
  target.value = row
  decision.value = 'approve'
  comment.value = ''
  approveVisible.value = true
}

async function submitDecision() {
  if (decision.value === 'reject' && !comment.value.trim()) {
    ElMessage.warning('驳回时请填写审批意见')
    return
  }
  approving.value = true
  try {
    if (decision.value === 'approve') {
      await leaveApi.approve(target.value.id, comment.value)
      ElMessage.success('已同意该请假申请')
    } else {
      await leaveApi.reject(target.value.id, comment.value)
      ElMessage.success('已驳回该请假申请')
    }
    approveVisible.value = false
    load()
    loadStats()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    approving.value = false
  }
}

// ------------------------------ 详情 / 导出 ------------------------------
const detailVisible = ref(false)
const detail = ref(null)

async function openDetail(row) {
  detail.value = await leaveApi.detail(row.id)
  detailVisible.value = true
}

async function exportExcel() {
  await leaveApi.exportExcel({
    status: query.status || undefined,
    leaveType: query.leaveType || undefined,
    keyword: query.keyword || undefined,
    startDate: query.startDate || undefined,
    endDate: query.endDate || undefined
  })
}

function timelineType(action) {
  if (action === 'APPROVE') return 'success'
  if (action === 'REJECT') return 'danger'
  if (action === 'WITHDRAW') return 'info'
  return 'primary'
}

function stepName(a) {
  const names = {
    SUBMIT: '提交申请',
    APPROVE: a.step === 2 ? '学校审批同意' : '班主任审批同意',
    REJECT: a.step === 2 ? '学校审批驳回' : '班主任审批驳回',
    WITHDRAW: '撤回申请'
  }
  return names[a.action] || a.action
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  margin-bottom: 12px;
}
:deep(.clickable-rows .el-table__row) {
  cursor: pointer;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
.flow-title {
  font-weight: 600;
  margin: 22px 0 14px;
}
.flow-action {
  font-weight: 600;
}
.nowrap {
  white-space: nowrap;
}
.mt-16 {
  margin-top: 16px;
}
.mb-12 {
  margin-bottom: 12px;
}
.mb-16 {
  margin-bottom: 16px;
}
</style>
