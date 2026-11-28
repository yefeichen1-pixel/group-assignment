<template>
  <div class="page message-page">
    <PageHeader
      title="家校留言"
      :description="store.isParent ? '与孩子的老师随时沟通，往来记录按主题长期留存' : '回复家长的留言，往来记录按主题长期留存'"
    />

    <div class="card layout">
      <!-- 左侧：留言主题列表 -->
      <div class="side">
        <div class="side-head">
          <el-button type="primary" icon="EditPen" class="new-btn" @click="openNew">发起留言</el-button>
          <el-input v-model="query.keyword" placeholder="搜索主题 / 学生姓名" clearable size="small" class="mt-8" @keyup.enter="search" @clear="search">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-radio-group v-model="query.status" size="small" class="mt-8" @change="search">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="OPEN">待回复</el-radio-button>
            <el-radio-button value="REPLIED">已回复</el-radio-button>
            <el-radio-button value="CLOSED">已关闭</el-radio-button>
          </el-radio-group>
        </div>
        <div v-loading="loading" class="thread-list">
          <div
            v-for="t in threads"
            :key="t.id"
            class="thread-item"
            :class="{ active: current && current.id === t.id }"
            @click="select(t)"
          >
            <div class="thread-row">
              <span class="thread-title ellipsis">{{ t.title }}</span>
              <el-badge v-if="t.unread" :value="t.unread" :max="99" class="thread-badge" />
            </div>
            <div class="thread-meta">
              <DictTag :dict="MSG_CATEGORY" :value="t.category" />
              <DictTag :dict="MSG_STATUS" :value="t.status" />
            </div>
            <div class="thread-last ellipsis">
              {{ t.counterpartName }} · 学生 {{ t.studentName }} · {{ t.lastReplyTime }}
            </div>
          </div>
          <el-empty v-if="!loading && !threads.length" description="暂无留言" :image-size="60" />
        </div>
        <div class="side-pager">
          <el-pagination layout="prev, pager, next" small :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
        </div>
      </div>

      <!-- 右侧：会话内容 -->
      <div class="chat">
        <template v-if="current">
          <div class="chat-head">
            <div class="chat-head-main">
              <div class="chat-title">
                {{ current.title }}
                <DictTag :dict="MSG_STATUS" :value="current.status" />
              </div>
              <div class="text-sub chat-sub">{{ chatSubText }} · 共 {{ replies.length }} 条往来</div>
            </div>
            <el-button v-if="store.isTeacher && current.status !== 'CLOSED'" size="small" plain icon="CircleClose" @click="closeThread">关闭主题</el-button>
          </div>

          <div ref="chatBox" class="chat-body">
            <div v-for="r in replies" :key="r.id" class="msg" :class="{ mine: r.mine }">
              <div class="msg-head">{{ r.mine ? '我' : r.senderName }} · {{ r.createdTime }}</div>
              <div class="bubble pre-wrap">{{ r.content }}</div>
              <AttachmentList v-if="r.attachments && r.attachments.length" :files="r.attachments" class="msg-files" />
            </div>
          </div>

          <div class="chat-input">
            <el-input
              v-model="draft"
              type="textarea"
              :rows="3"
              resize="none"
              placeholder="输入回复内容，Ctrl + Enter 发送"
              @keydown.ctrl.enter="send"
            />
            <div class="chat-input-foot">
              <span class="text-sub">{{ current.status === 'CLOSED' ? '该主题已关闭，继续回复会重新打开' : '' }}</span>
              <el-button type="primary" icon="Promotion" :loading="sending" :disabled="!draft.trim()" @click="send">发送</el-button>
            </div>
          </div>
        </template>
        <el-empty v-else description="请选择左侧留言主题，或点击“发起留言”" />
      </div>
    </div>

    <!-- 发起留言 -->
    <el-dialog v-model="newVisible" title="发起留言" width="580px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="newRef" :model="newForm" :rules="newRules" label-width="90px">
        <el-form-item label="留言分类" prop="category">
          <el-radio-group v-model="newForm.category">
            <el-radio-button v-for="(v, k) in MSG_CATEGORY" :key="k" :value="k">{{ v.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="主题" prop="title">
          <el-input v-model="newForm.title" maxlength="200" show-word-limit placeholder="一句话概括要沟通的事项" />
        </el-form-item>
        <template v-if="store.isTeacher">
          <el-form-item label="班级" prop="classId">
            <el-select v-model="newForm.classId" placeholder="请选择班级" style="width: 100%" @change="onNewClassChange">
              <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生" prop="studentId">
            <el-select v-model="newForm.studentId" filterable placeholder="请选择学生（留言将发送给其家长）" style="width: 100%">
              <el-option v-for="s in students" :key="s.id" :value="s.id" :label="`${s.realName}（${s.studentNo}）`" />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item v-else label="接收教师" prop="teacherId">
          <el-select v-model="newForm.teacherId" clearable placeholder="默认发送给班主任" style="width: 100%">
            <el-option v-for="t in teacherOptions" :key="t.id" :value="t.id" :label="`${t.label}${t.head ? '（班主任）' : ''}`" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容" prop="content">
          <el-input v-model="newForm.content" type="textarea" :rows="6" placeholder="请描述您想沟通或咨询的问题" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="newVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createThread">发送</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { messageApi, commonApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { MSG_CATEGORY, MSG_STATUS } from '@/utils/dict'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'
import AttachmentList from '@/components/AttachmentList.vue'

const route = useRoute()
const store = useUserStore()

const threads = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 20, keyword: '', status: '' })

const current = ref(null)
const replies = ref([])
const chatSubText = computed(() => {
  if (!current.value) return ''
  const c = current.value
  return store.isParent ? `沟通对象：${c.counterpartName} 老师` : `沟通对象：${c.counterpartName}（学生 ${c.studentName} 的家长）`
})
const chatBox = ref(null)
const draft = ref('')
const sending = ref(false)

onMounted(async () => {
  await load()
  if (route.query.id) {
    try {
      await applyDetail(await messageApi.detail(route.query.id))
    } catch (e) {
      // 错误提示已统一处理
    }
  } else if (threads.value.length) {
    select(threads.value[0])
  }
})

async function load() {
  loading.value = true
  try {
    const data = await messageApi.threads({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      status: query.status || undefined
    })
    threads.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    threads.value = []
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

async function applyDetail(data) {
  current.value = data.thread
  replies.value = data.replies || []
  await nextTick()
  if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight
}

async function select(thread) {
  try {
    await applyDetail(await messageApi.detail(thread.id))
    // 打开后未读数变化，静默刷新列表与角标
    load()
    store.fetchBadges()
  } catch (e) {
    // 错误提示已统一处理
  }
}

async function send() {
  if (!draft.value.trim()) return
  sending.value = true
  try {
    await messageApi.reply(current.value.id, { content: draft.value })
    draft.value = ''
    await applyDetail(await messageApi.detail(current.value.id))
    load()
    store.fetchBadges()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    sending.value = false
  }
}

async function closeThread() {
  try {
    await ElMessageBox.confirm('关闭后该主题不再接受回复（家长仍可回复以重新打开），确定关闭？', '关闭主题', { type: 'warning' })
    await messageApi.close(current.value.id)
    ElMessage.success('主题已关闭')
    await applyDetail(await messageApi.detail(current.value.id))
    load()
  } catch (e) {
    // 取消或失败
  }
}

// ------------------------------ 发起留言 ------------------------------
const newVisible = ref(false)
const creating = ref(false)
const newRef = ref(null)
const classes = ref([])
const students = ref([])
const teacherOptions = ref([])
const newForm = reactive({ category: 'CONSULT', title: '', classId: null, studentId: null, teacherId: null, content: '' })
const newRules = {
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
  title: [{ required: true, message: '请输入主题', trigger: 'blur' }],
  classId: [{ required: true, message: '请选择班级', trigger: 'change' }],
  studentId: [{ required: true, message: '请选择学生', trigger: 'change' }],
  content: [{ required: true, message: '请输入内容', trigger: 'blur' }]
}

async function openNew() {
  Object.assign(newForm, { category: 'CONSULT', title: '', classId: null, studentId: null, teacherId: null, content: '' })
  try {
    if (!classes.value.length) classes.value = (await commonApi.classes()) || []
    if (store.isTeacher) {
      if (!newForm.classId && classes.value.length) {
        newForm.classId = classes.value[0].id
        await loadStudents(newForm.classId)
      }
    } else {
      // 家长：可选本班班主任与任课教师
      const list = (await commonApi.teachings({ classId: store.user?.classId })) || []
      const seen = new Map()
      list.forEach((t) => seen.set(t.teacherId, { id: t.teacherId, label: t.teacherName + ' · ' + t.subjectName, head: t.headTeacher }))
      teacherOptions.value = [...seen.values()].sort((a, b) => (b.head ? 1 : 0) - (a.head ? 1 : 0))
    }
  } catch (e) {
    // 错误提示已统一处理
  }
  newVisible.value = true
}

async function loadStudents(classId) {
  students.value = classId ? (await commonApi.students(classId)) || [] : []
}

async function onNewClassChange() {
  newForm.studentId = null
  await loadStudents(newForm.classId)
}

async function createThread() {
  await newRef.value.validate()
  creating.value = true
  try {
    await messageApi.create(newForm)
    ElMessage.success('留言已发送')
    newVisible.value = false
    query.page = 1
    await load()
    if (threads.value.length) select(threads.value[0])
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    creating.value = false
  }
}
</script>

<style scoped>
.layout {
  display: flex;
  height: calc(100vh - var(--hsp-header-h) - 104px);
  min-height: 480px;
  padding: 0;
  overflow: hidden;
}
.side {
  width: 300px;
  flex-shrink: 0;
  border-right: 1px solid #eef1f6;
  display: flex;
  flex-direction: column;
}
.side-head {
  padding: 14px 14px 10px;
  border-bottom: 1px solid #eef1f6;
}
.new-btn {
  width: 100%;
}
.thread-list {
  flex: 1;
  overflow-y: auto;
}
.thread-item {
  padding: 12px 14px;
  border-bottom: 1px solid #f4f6fb;
  cursor: pointer;
  transition: background 0.15s;
}
.thread-item:hover {
  background: #f9faff;
}
.thread-item.active {
  background: var(--el-color-primary-light-9);
  border-left: 3px solid var(--el-color-primary);
  padding-left: 11px;
}
.thread-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.thread-title {
  flex: 1;
  font-weight: 600;
}
.thread-badge :deep(.el-badge__content) {
  position: static;
  transform: none;
}
.thread-meta {
  display: flex;
  gap: 6px;
  margin: 6px 0;
}
.thread-last {
  font-size: 12px;
  color: var(--hsp-text-sub);
}
.side-pager {
  display: flex;
  justify-content: center;
  padding: 8px 0;
  border-top: 1px solid #f4f6fb;
}

.chat {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 20px;
  border-bottom: 1px solid #eef1f6;
}
.chat-title {
  font-size: 16px;
  font-weight: 700;
  display: flex;
  gap: 8px;
  align-items: center;
}
.chat-sub {
  font-size: 12px;
  margin-top: 4px;
}
.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
  background: #f7f9fc;
}
.msg {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  margin-bottom: 14px;
}
.msg.mine {
  align-items: flex-end;
}
.msg-head {
  font-size: 12px;
  color: var(--hsp-text-sub);
  margin-bottom: 4px;
}
.bubble {
  max-width: 72%;
  padding: 10px 14px;
  border-radius: 4px 14px 14px 14px;
  background: #fff;
  box-shadow: 0 1px 2px rgba(31, 45, 61, 0.08);
}
.msg.mine .bubble {
  background: var(--el-color-primary);
  color: #fff;
  border-radius: 14px 4px 14px 14px;
}
.msg-files {
  margin-top: 6px;
  max-width: 72%;
}
.chat-input {
  padding: 12px 20px 14px;
  border-top: 1px solid #eef1f6;
}
.chat-input-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
  font-size: 12px;
}
.mt-8 {
  margin-top: 8px;
}
@media (max-width: 768px) {
  .layout {
    flex-direction: column;
    height: auto;
  }
  .side {
    width: 100%;
    max-height: 300px;
    border-right: none;
    border-bottom: 1px solid #eef1f6;
  }
  .chat {
    min-height: 420px;
  }
}
</style>
