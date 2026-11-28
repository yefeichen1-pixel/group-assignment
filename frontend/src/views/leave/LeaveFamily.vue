<template>
  <div class="page">
    <PageHeader
      :title="store.isParent ? '请假管理' : '我的请假'"
      description="在线提交请假申请，班主任审批（超过 72 小时转学校审批），全过程留痕"
    >
      <el-button type="primary" icon="Plus" @click="openApply">发起请假</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.status" @change="search">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button v-for="(v, k) in LEAVE_STATUS" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
      </div>

      <el-table :data="list" :empty-text="'暂无请假记录'" v-loading="loading" class="clickable-rows" @row-click="openDetail">
        <el-table-column label="请假单号" prop="leaveNo" width="150" />
        <el-table-column label="类型" width="80">
          <template #default="{ row }"><DictTag :dict="LEAVE_TYPE" :value="row.leaveType" /></template>
        </el-table-column>
        <el-table-column label="请假时间" min-width="300">
          <template #default="{ row }">
            <div>{{ row.startTime }} ~</div>
            <div class="text-sub">{{ row.endTime }}（{{ row.durationText }}）</div>
          </template>
        </el-table-column>
        <el-table-column label="事由" prop="reason" min-width="200" show-overflow-tooltip />
        <el-table-column label="申请人" prop="applicantName" width="90" />
        <el-table-column label="状态" width="150">
          <template #default="{ row }">
            <DictTag :dict="LEAVE_STATUS" :value="row.status" />
            <el-tag v-if="row.needParentAck && store.isParent" type="warning" size="small" effect="plain" class="mt-4">待我确认</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link icon="View" @click.stop="openDetail(row)">详情</el-button>
            <el-button v-if="store.isParent && row.needParentAck" link type="primary" icon="Check" @click.stop="ack(row)">确认知晓</el-button>
            <el-button
              v-if="row.applicantId === store.user?.id && (row.status === 'PENDING_TEACHER' || row.status === 'PENDING_SCHOOL')"
              link type="warning" icon="RefreshLeft" @click.stop="withdraw(row)"
            >撤回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>

    <!-- 发起请假 -->
    <el-dialog v-model="applyVisible" title="发起请假" width="580px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="applyRef" :model="applyForm" :rules="applyRules" label-width="90px">
        <el-form-item label="请假类型" prop="leaveType">
          <el-radio-group v-model="applyForm.leaveType">
            <el-radio-button v-for="(v, k) in LEAVE_TYPE" :key="k" :value="k">{{ v.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="请假时间" prop="timeRange">
          <el-date-picker
            v-model="applyForm.timeRange"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            style="width: 100%"
          />
          <div class="hint" v-if="durationPreview">共请假 {{ durationPreview }}<span v-if="needSchool">，超过 72 小时需班主任和学校两级审批</span><span v-else>，由班主任审批</span></div>
        </el-form-item>
        <el-form-item label="请假事由" prop="reason">
          <el-input v-model="applyForm.reason" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请说明请假原因" />
        </el-form-item>
        <el-form-item label="证明材料">
          <FileUpload v-model="applyForm.attachments" :limit="3" />
          <div class="hint">病历、诊断证明、比赛通知等（选填）</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 详情 / 审批流程 -->
    <el-drawer v-model="detailVisible" title="请假详情" size="520px">
      <template v-if="detail">
        <div class="detail-head">
          <DictTag :dict="LEAVE_STATUS" :value="detail.status" />
          <span class="text-sub">{{ detail.leaveNo }}</span>
        </div>
        <el-descriptions :column="1" border class="mt-16">
          <el-descriptions-item label="学生">{{ detail.studentName }}<span v-if="detail.className"> · {{ detail.className }}</span></el-descriptions-item>
          <el-descriptions-item label="申请人">{{ detail.applicantName }}（{{ detail.applicantRole === 'PARENT' ? '家长' : '学生本人' }}）</el-descriptions-item>
          <el-descriptions-item label="请假类型">{{ detail.leaveTypeText }}</el-descriptions-item>
          <el-descriptions-item label="请假时间">{{ detail.startTime }} ~ {{ detail.endTime }}</el-descriptions-item>
          <el-descriptions-item label="请假时长">{{ detail.durationText }}</el-descriptions-item>
          <el-descriptions-item label="请假事由"><div class="pre-wrap">{{ detail.reason }}</div></el-descriptions-item>
          <el-descriptions-item label="证明材料">
            <AttachmentList v-if="detail.attachments && detail.attachments.length" :files="detail.attachments" />
            <span v-else class="text-sub">无</span>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.parentAckTime" label="家长确认">{{ detail.parentAckTime }}</el-descriptions-item>
        </el-descriptions>

        <div class="flow-title">审批流程</div>
        <el-timeline>
          <el-timeline-item
            v-for="a in detail.approvals"
            :key="a.id"
            :type="timelineType(a.action)"
            :timestamp="a.approveTime"
            placement="top"
          >
            <div class="flow-action">{{ stepName(a) }}</div>
            <div class="text-sub">{{ a.approverName }}<span v-if="a.comment">：{{ a.comment }}</span></div>
          </el-timeline-item>
          <el-timeline-item v-if="detail.status === 'PENDING_TEACHER'" type="warning" placement="top">等待班主任审批</el-timeline-item>
          <el-timeline-item v-if="detail.status === 'PENDING_SCHOOL'" type="warning" placement="top">班主任已同意，等待学校审批</el-timeline-item>
        </el-timeline>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { leaveApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { LEAVE_TYPE, LEAVE_STATUS } from '@/utils/dict'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'
import FileUpload from '@/components/FileUpload.vue'
import AttachmentList from '@/components/AttachmentList.vue'

const route = useRoute()
const store = useUserStore()

const { list, total, loading, query, load, search } = usePaging((q) => leaveApi.page({ page: q.page, size: q.size, status: q.status || undefined }), {
  status: ''
})

onMounted(async () => {
  await load()
  if (route.query.status) {
    query.status = route.query.status
    search()
  }
  if (route.query.id) {
    try {
      detail.value = await leaveApi.detail(route.query.id)
      detailVisible.value = true
    } catch (e) {
      // 错误提示已统一处理
    }
  }
})

// ------------------------------ 发起请假 ------------------------------
const applyVisible = ref(false)
const applying = ref(false)
const applyRef = ref(null)
const applyForm = reactive({ leaveType: 'SICK', timeRange: [], reason: '', attachments: [] })

const applyRules = {
  leaveType: [{ required: true, message: '请选择请假类型', trigger: 'change' }],
  timeRange: [{ required: true, message: '请选择请假时间', trigger: 'change' }],
  reason: [{ required: true, message: '请填写请假事由', trigger: 'blur' }]
}

const durationHours = computed(() => {
  const [s, e] = applyForm.timeRange || []
  if (!s || !e) return 0
  return (new Date(e.replace(' ', 'T')) - new Date(s.replace(' ', 'T'))) / 3600000
})
const needSchool = computed(() => durationHours.value > 72)
const durationPreview = computed(() => {
  const h = durationHours.value
  if (h <= 0) return ''
  const days = Math.floor(h / 24)
  const rest = +(h % 24).toFixed(1)
  if (days === 0) return `${rest} 小时`
  return rest ? `${days} 天 ${rest} 小时` : `${days} 天`
})

function openApply() {
  Object.assign(applyForm, { leaveType: 'SICK', timeRange: [], reason: '', attachments: [] })
  applyVisible.value = true
}

async function submitApply() {
  if (durationHours.value <= 0) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  await applyRef.value.validate()
  applying.value = true
  try {
    const [startTime, endTime] = applyForm.timeRange
    await leaveApi.apply({ ...applyForm, startTime, endTime })
    ElMessage.success('请假申请已提交，等待班主任审批')
    applyVisible.value = false
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    applying.value = false
  }
}

// ------------------------------ 详情 / 确认 / 撤回 ------------------------------
const detailVisible = ref(false)
const detail = ref(null)

async function openDetail(row) {
  detail.value = await leaveApi.detail(row.id)
  detailVisible.value = true
}

async function ack(row) {
  await leaveApi.ack(row.id)
  ElMessage.success('已确认知晓')
  load()
}

async function withdraw(row) {
  try {
    await ElMessageBox.confirm('确定撤回这条请假申请吗？', '提示', { type: 'warning' })
    await leaveApi.withdraw(row.id)
    ElMessage.success('已撤回')
    load()
  } catch (e) {
    // 取消或失败
  }
}

function timelineType(action) {
  if (action === 'APPROVE') return 'success'
  if (action === 'REJECT') return 'danger'
  if (action === 'WITHDRAW') return 'info'
  return 'primary'
}

function stepName(a) {
  const names = { SUBMIT: '提交申请', APPROVE: a.step === 2 ? '学校审批同意' : '班主任审批同意', REJECT: a.step === 2 ? '学校审批驳回' : '班主任审批驳回', WITHDRAW: '撤回申请' }
  return names[a.action] || a.action
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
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
.hint {
  color: var(--hsp-text-sub);
  font-size: 12px;
  line-height: 1.8;
}
.detail-head {
  display: flex;
  gap: 10px;
  align-items: center;
}
.flow-title {
  font-weight: 600;
  margin: 22px 0 14px;
}
.flow-action {
  font-weight: 600;
}
.mt-16 {
  margin-top: 16px;
}
.mt-4 {
  margin-top: 4px;
}
</style>
