<template>
  <div class="page">
    <PageHeader title="账号管理" description="统一管理学校管理员、教师、学生、家长四方账号">
      <el-button icon="Download" @click="exportUsers">导出</el-button>
      <el-button icon="Upload" @click="openImport">批量导入学生</el-button>
      <el-button type="primary" icon="Plus" @click="openEdit()">新增账号</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-radio-group v-model="query.role" @change="search">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button v-for="(v, k) in ROLE" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
        <el-select v-model="query.classId" placeholder="全部班级" clearable style="width: 150px" @change="search">
          <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="search">
          <el-option :value="1" label="正常" />
          <el-option :value="0" label="停用" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="账号 / 姓名 / 学号 / 手机号 / 孩子姓名" clearable style="width: 280px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>

      <el-table :data="list" :empty-text="'暂无账号'" v-loading="loading">
        <el-table-column label="用户" min-width="180">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="avatar-name sm" :style="{ background: avatarColor(row.realName) }">{{ initials(row.realName) }}</span>
              <div>
                <div class="user-real">{{ row.realName }}</div>
                <div class="text-sub">{{ row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110">
          <template #default="{ row }"><DictTag :dict="ROLE" :value="row.role" /></template>
        </el-table-column>
        <el-table-column label="班级 / 关联学生" min-width="170">
          <template #default="{ row }">
            <div v-if="row.className">{{ row.className }}</div>
            <div v-if="row.role === 'PARENT'" class="text-sub">孩子：{{ row.studentName || '未绑定' }}</div>
            <span v-else-if="!row.className" class="text-sub">—</span>
          </template>
        </el-table-column>
        <el-table-column label="学号" prop="studentNo" width="110" />
        <el-table-column label="手机号" prop="phone" width="130" />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" :disabled="row.id === store.user?.id" @change="(val) => toggleStatus(row, val)" />
          </template>
        </el-table-column>
        <el-table-column label="最后登录" width="150">
          <template #default="{ row }">{{ row.lastLoginTime || '从未登录' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="resetPassword(row)">重置密码</el-button>
            <el-button link type="danger" :disabled="row.id === store.user?.id" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          layout="total, sizes, prev, pager, next"
          :total="total"
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :page-sizes="[10, 20, 50]"
          @current-change="load"
          @size-change="search"
        />
      </div>
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑账号' : '新增账号'" width="600px" destroy-on-close :close-on-click-modal="false">
      <el-alert v-if="!form.id" type="info" show-icon :closable="false" class="mb-16" title="新增账号的默认密码为 123456，用户登录后可在个人中心修改" />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色" prop="role">
          <el-radio-group v-model="form.role" :disabled="!!form.id" @change="onRoleChange">
            <el-radio-button v-for="(v, k) in ROLE" :key="k" :value="k">{{ v.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="登录账号" prop="username">
              <el-input v-model="form.username" :disabled="!!form.id" placeholder="字母开头，3-20 位" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" prop="realName">
              <el-input v-model="form.realName" placeholder="真实姓名" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="性别">
              <el-radio-group v-model="form.gender">
                <el-radio :value="1">男</el-radio>
                <el-radio :value="2">女</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" maxlength="11" placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
        <template v-if="form.role === 'STUDENT'">
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="学号" prop="studentNo">
                <el-input v-model="form.studentNo" placeholder="如 20260101" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="班级" prop="classId">
                <el-select v-model="form.classId" style="width: 100%" placeholder="请选择班级">
                  <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
        </template>
        <el-form-item v-if="form.role === 'PARENT'" label="关联学生" prop="studentId">
          <el-select
            v-model="form.studentId"
            filterable
            remote
            :remote-method="searchStudents"
            :loading="searching"
            placeholder="输入学生姓名或学号搜索"
            style="width: 100%"
          >
            <el-option v-for="s in studentOptions" :key="s.id" :value="s.id" :label="`${s.realName} · ${s.className || ''} · ${s.studentNo}`" />
          </el-select>
          <div class="hint">一个家长账号绑定一名学生；一名学生只能绑定一个家长账号</div>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 批量导入学生 -->
    <el-dialog v-model="importVisible" title="批量导入学生" width="560px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="导入班级">
          <el-select v-model="importClassId" style="width: 100%" placeholder="请选择学生所属班级">
            <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="c.className" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-alert type="info" show-icon :closable="false" class="mb-12">
        <template #title>
          模板列：学号、姓名、性别、手机号。
          <el-link type="primary" @click="downloadTemplate">下载导入模板</el-link>
          导入时会自动为每名学生创建家长账号（p+学号，默认密码 123456）。
        </template>
      </el-alert>
      <el-upload drag :auto-upload="false" :limit="1" accept=".xlsx" :on-change="(f) => (file = f.raw)" :on-remove="() => (file = null)">
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽文件到此处，或 <em>点击选择</em></div>
      </el-upload>
      <div v-if="importResult" class="import-result">
        <div>
          共 {{ importResult.total }} 行，成功 <b class="text-success">{{ importResult.success }}</b> 行，失败 <b class="text-danger">{{ importResult.fail }}</b> 行
        </div>
        <div v-for="e in importResult.errors" :key="e" class="text-danger">{{ e }}</div>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :disabled="!file || !importClassId" :loading="importing" @click="doImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi, commonApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { initials, avatarColor } from '@/utils/format'
import { ROLE } from '@/utils/dict'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import DictTag from '@/components/DictTag.vue'

const route = useRoute()
const store = useUserStore()

const { list, total, loading, query, load, search } = usePaging(
  (q) =>
    adminApi.users({
      page: q.page,
      size: q.size,
      role: q.role || undefined,
      classId: q.classId || undefined,
      status: q.status === '' || q.status === null ? undefined : q.status,
      keyword: q.keyword || undefined
    }),
  { role: '', classId: null, status: '', keyword: '', size: 20 }
)

const classes = ref([])

onMounted(async () => {
  if (route.query.role) query.role = String(route.query.role)
  try {
    classes.value = (await commonApi.classes()) || []
  } catch (e) {
    // 错误提示已统一处理
  }
  load()
})

// ------------------------------ 新增 / 编辑 ------------------------------
const editVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const emptyForm = () => ({
  id: null,
  username: '',
  realName: '',
  role: 'STUDENT',
  gender: 1,
  phone: '',
  email: '',
  studentNo: '',
  classId: null,
  studentId: null,
  remark: ''
})
const form = reactive(emptyForm())

const rules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { pattern: /^[A-Za-z][A-Za-z0-9_]{2,19}$/, message: '字母开头，由字母、数字、下划线组成，3-20 位', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  studentNo: [{ required: true, message: '请输入学号', trigger: 'blur' }],
  classId: [{ required: true, message: '请选择班级', trigger: 'change' }],
  studentId: [{ required: true, message: '请选择关联的学生', trigger: 'change' }]
}

const studentOptions = ref([])
const searching = ref(false)

async function searchStudents(keyword) {
  if (!keyword) return
  searching.value = true
  try {
    const data = await adminApi.users({ role: 'STUDENT', keyword, size: 50 })
    studentOptions.value = data.list || []
  } catch (e) {
    studentOptions.value = []
  } finally {
    searching.value = false
  }
}

function onRoleChange() {
  form.studentNo = ''
  form.classId = classes.value[0]?.id || null
  form.studentId = null
}

async function openEdit(row) {
  Object.assign(form, emptyForm())
  studentOptions.value = []
  if (row) {
    Object.assign(form, {
      id: row.id,
      username: row.username,
      realName: row.realName,
      role: row.role,
      gender: row.gender || 0,
      phone: row.phone || '',
      email: row.email || '',
      studentNo: row.studentNo || '',
      classId: row.classId || null,
      studentId: row.studentId || null,
      remark: row.remark || ''
    })
    // 家长：把已绑定的学生放进选项，保证下拉框能显示
    if (row.role === 'PARENT' && row.studentId) {
      studentOptions.value = [{ id: row.studentId, realName: row.studentName, className: row.className, studentNo: '' }]
    }
  } else {
    form.classId = classes.value[0]?.id || null
  }
  editVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    // 不传 status：编辑时不改变账号的启停状态
    await adminApi.saveUser(form.id, { ...form })
    ElMessage.success('账号已保存')
    editVisible.value = false
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row, enabled) {
  try {
    await ElMessageBox.confirm(`确定${enabled ? '启用' : '停用'}账号「${row.realName}（${row.username}）」吗？停用后该用户将无法登录。`, '提示', { type: 'warning' })
    await adminApi.changeStatus(row.id, enabled ? 1 : 0)
    row.status = enabled ? 1 : 0
    ElMessage.success(enabled ? '已启用' : '已停用')
  } catch (e) {
    // 取消或失败
  }
}

async function resetPassword(row) {
  try {
    await ElMessageBox.confirm(`将「${row.realName}」的密码重置为默认密码 123456？`, '重置密码', { type: 'warning' })
    await adminApi.resetPassword(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch (e) {
    // 取消或失败
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除账号「${row.realName}（${row.username}）」吗？`, '删除账号', { type: 'warning' })
    await adminApi.removeUser(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    // 取消或失败（有业务数据的账号后端会拒绝并提示）
  }
}

// ------------------------------ 导入 / 导出 ------------------------------
const importVisible = ref(false)
const importing = ref(false)
const importClassId = ref(null)
const file = ref(null)
const importResult = ref(null)

function openImport() {
  file.value = null
  importResult.value = null
  importClassId.value = null
  importVisible.value = true
}

async function downloadTemplate() {
  await adminApi.userTemplate()
}

async function doImport() {
  importing.value = true
  try {
    importResult.value = await adminApi.importStudents(file.value, importClassId.value)
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    importing.value = false
  }
}

async function exportUsers() {
  await adminApi.exportUsers(query.role || undefined)
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.user-real {
  font-weight: 600;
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
.import-result {
  margin-top: 14px;
  line-height: 1.9;
}
.mb-12 {
  margin-bottom: 12px;
}
.mb-16 {
  margin-bottom: 16px;
}
</style>
