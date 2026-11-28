<template>
  <div class="page">
    <PageHeader title="通知发布" :description="store.isAdmin ? '发布学校公告、年级通知与班级通知，并跟踪阅读情况' : '向任教年级、班级发布通知，并跟踪阅读情况'">
      <el-button type="primary" icon="Plus" @click="openEdit()">新建通知</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.status" @change="search">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button v-for="(v, k) in NOTICE_STATUS" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
        <el-input v-model="query.keyword" placeholder="搜索通知标题" clearable style="width: 220px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>

      <el-table :data="list" :empty-text="'暂无通知，点击右上角“新建通知”发布第一条通知'" v-loading="loading">
        <el-table-column label="标题" min-width="230">
          <template #default="{ row }">
            <el-tag v-if="row.isTop === 1" type="danger" size="small" effect="dark" class="mr-8">置顶</el-tag>
            <span class="link" @click="view(row)">{{ row.title }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }"><DictTag :dict="NOTICE_TYPE" :value="row.noticeType" /></template>
        </el-table-column>
        <el-table-column label="发布范围" width="110">
          <template #default="{ row }">{{ scopeText(row) }}</template>
        </el-table-column>
        <el-table-column label="发布时间" width="160">
          <template #default="{ row }">{{ row.publishTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><DictTag :dict="NOTICE_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="阅读情况" width="200">
          <template #default="{ row }">
            <template v-if="row.status === 'PUBLISHED'">
              <div class="read-text">已读 {{ row.readCount }} / {{ row.recipientCount }} 人（{{ readRate(row) }}%）</div>
              <el-progress :percentage="readRate(row)" :stroke-width="8" :status="readRate(row) >= 80 ? 'success' : ''" :show-text="false" />
            </template>
            <span v-else class="text-sub">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="270" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" icon="View" @click="view(row)">查看</el-button>
            <el-button link type="primary" icon="EditPen" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" icon="Promotion" @click="publish(row)">发布</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="warning" icon="RefreshLeft" @click="withdraw(row)">撤回</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link :type="row.isTop === 1 ? 'info' : 'danger'" @click="toggleTop(row)">
              {{ row.isTop === 1 ? '取消置顶' : '置顶' }}
            </el-button>
            <el-button link type="danger" icon="Delete" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>

    <!-- 新建 / 编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑通知' : '新建通知'" width="720px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" placeholder="请输入通知标题" maxlength="200" show-word-limit />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="10">
            <el-form-item label="通知类型" prop="noticeType">
              <el-select v-model="form.noticeType" style="width: 100%">
                <el-option v-for="(v, k) in NOTICE_TYPE" :key="k" :value="k" :label="v.label" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="14">
            <el-form-item label="发布范围" prop="scopeType">
              <el-radio-group v-model="form.scopeType">
                <el-radio-button v-if="store.isAdmin" value="ALL">全校</el-radio-button>
                <el-radio-button value="GRADE">年级</el-radio-button>
                <el-radio-button value="CLASS">班级</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-if="form.scopeType !== 'ALL'" :gutter="12">
          <el-col v-if="form.scopeType === 'GRADE'" :span="12">
            <el-form-item label="目标年级" prop="targetGrade">
              <el-select v-model="form.targetGrade" placeholder="请选择年级" style="width: 100%">
                <el-option v-for="g in grades" :key="g" :value="g" :label="g" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col v-else :span="12">
            <el-form-item label="目标班级" prop="targetClassId">
              <el-select v-model="form.targetClassId" placeholder="请选择班级" style="width: 100%" filterable>
                <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="正文" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="9" placeholder="请输入通知正文" />
        </el-form-item>
        <el-form-item label="附件">
          <FileUpload v-model="form.attachments" />
        </el-form-item>
        <el-form-item label="置顶">
          <el-switch v-model="form.isTop" active-text="显示在列表最前" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button plain :loading="saving" @click="save(false)">保存草稿</el-button>
        <el-button type="primary" :loading="saving" @click="save(true)">
          {{ form.id && originStatus === 'PUBLISHED' ? '保存修改' : '保存并发布' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { noticeApi, commonApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { NOTICE_TYPE, NOTICE_STATUS } from '@/utils/dict'
import { scopeText } from '@/utils/format'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'
import FileUpload from '@/components/FileUpload.vue'

const router = useRouter()
const store = useUserStore()

const { list, total, loading, query, load, search } = usePaging(
  (q) => noticeApi.mine({ page: q.page, size: q.size, keyword: q.keyword || undefined, status: q.status || undefined }),
  { keyword: '', status: '' }
)

const classes = ref([])
const grades = ref([])
const editVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const originStatus = ref('')

const emptyForm = () => ({
  id: null,
  title: '',
  content: '',
  noticeType: store.isAdmin ? 'SCHOOL' : 'CLASS',
  scopeType: store.isAdmin ? 'ALL' : 'CLASS',
  targetGrade: '',
  targetClassId: classes.value[0]?.id || null,
  attachments: [],
  isTop: false
})
const form = reactive(emptyForm())

const rules = {
  title: [{ required: true, message: '请输入通知标题', trigger: 'blur' }],
  noticeType: [{ required: true, message: '请选择通知类型', trigger: 'change' }],
  scopeType: [{ required: true, message: '请选择发布范围', trigger: 'change' }],
  targetGrade: [
    {
      validator: (rule, value, callback) => {
        if (form.scopeType === 'GRADE' && !value) callback(new Error('请选择目标年级'))
        else callback()
      },
      trigger: 'change'
    }
  ],
  targetClassId: [
    {
      validator: (rule, value, callback) => {
        if (form.scopeType === 'CLASS' && !value) callback(new Error('请选择目标班级'))
        else callback()
      },
      trigger: 'change'
    }
  ],
  content: [{ required: true, message: '请输入通知正文', trigger: 'blur' }]
}

onMounted(async () => {
  load()
  try {
    const [c, g] = await Promise.all([commonApi.classes(), commonApi.grades()])
    classes.value = c || []
    grades.value = g || []
  } catch (e) {
    // 错误提示已统一处理
  }
})

function openEdit(row) {
  Object.assign(form, emptyForm())
  if (row) {
    Object.assign(form, {
      id: row.id,
      title: row.title,
      content: row.content,
      noticeType: row.noticeType,
      scopeType: row.scopeType,
      targetGrade: row.targetGrade || '',
      targetClassId: row.targetClassId || null,
      attachments: row.attachments || [],
      isTop: row.isTop === 1
    })
    originStatus.value = row.status
  } else {
    originStatus.value = ''
  }
  editVisible.value = true
}

async function save(publish) {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = {
      ...form,
      targetGrade: form.scopeType === 'GRADE' ? form.targetGrade : null,
      targetClassId: form.scopeType === 'CLASS' ? form.targetClassId : null,
      publish
    }
    if (form.id) await noticeApi.update(form.id, payload)
    else await noticeApi.create(payload)
    ElMessage.success(publish ? '通知已发布' : '已保存为草稿')
    editVisible.value = false
    load()
    store.fetchBadges()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

function view(row) {
  router.push(`/${store.rolePath}/notice/${row.id}`)
}

function readRate(row) {
  if (!row.recipientCount) return 0
  return Math.round((row.readCount / row.recipientCount) * 100)
}

async function publish(row) {
  await noticeApi.publish(row.id)
  ElMessage.success('通知已发布，已向接收人发送提醒')
  load()
}

async function withdraw(row) {
  try {
    await ElMessageBox.confirm(`撤回后接收人将无法查看「${row.title}」，确定撤回吗？`, '撤回通知', { type: 'warning' })
    await noticeApi.withdraw(row.id)
    ElMessage.success('通知已撤回')
    load()
  } catch (e) {
    // 取消或失败
  }
}

async function toggleTop(row) {
  await noticeApi.top(row.id, row.isTop !== 1)
  load()
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除通知「${row.title}」吗？删除后不可恢复。`, '删除通知', { type: 'warning' })
    await noticeApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    // 取消或失败
  }
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.link {
  font-weight: 600;
  cursor: pointer;
}
.link:hover {
  color: var(--el-color-primary);
}
.mr-8 {
  margin-right: 8px;
}
.read-text {
  font-size: 12px;
  color: var(--hsp-text-sub);
  margin-bottom: 2px;
  white-space: nowrap;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
