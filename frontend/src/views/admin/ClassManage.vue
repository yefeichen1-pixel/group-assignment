<template>
  <div class="page">
    <PageHeader title="班级管理" description="维护年级班级与班主任，查看班级学生名单">
      <el-button type="primary" icon="Plus" @click="openEdit()">新增班级</el-button>
    </PageHeader>

    <div class="card table-card">
      <div class="toolbar">
        <el-select v-model="query.gradeName" placeholder="全部年级" clearable style="width: 140px" @change="search">
          <el-option v-for="g in grades" :key="g" :value="g" :label="g" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="搜索班级名称" clearable style="width: 200px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>

      <el-table :data="list" :empty-text="'暂无班级'" v-loading="loading">
        <el-table-column label="班级" min-width="170">
          <template #default="{ row }">
            <div class="class-name">{{ row.className }}</div>
            <div class="text-sub">{{ row.enrollmentYear }} 年入学</div>
          </template>
        </el-table-column>
        <el-table-column label="年级" prop="gradeName" width="90" />
        <el-table-column label="班主任" width="120">
          <template #default="{ row }">{{ row.headTeacherName || '未设置' }}</template>
        </el-table-column>
        <el-table-column label="学生人数" width="110" align="center">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openStudents(row)">{{ row.studentCount }} 人</el-link>
          </template>
        </el-table-column>
        <el-table-column label="教室" prop="classroom" width="120" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="plain">{{ row.status === 1 ? '在读' : '已归档' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openStudents(row)">学生名单</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑班级' : '新增班级'" width="560px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="年级" prop="gradeName">
          <el-select v-model="form.gradeName" filterable allow-create default-first-option style="width: 100%" placeholder="选择或输入年级，如：高一">
            <el-option v-for="g in grades" :key="g" :value="g" :label="g" />
          </el-select>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="班号" prop="classNo">
              <el-input-number v-model="form.classNo" :min="1" :max="99" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="入学年份" prop="enrollmentYear">
              <el-input-number v-model="form.enrollmentYear" :min="2000" :max="2100" :controls="false" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="班级名称" prop="className">
          <el-input v-model="form.className" maxlength="50">
            <template #append><el-button @click="autoName">自动生成</el-button></template>
          </el-input>
          <div class="hint">命名规则：年级(班号)班，如 高一(1)班</div>
        </el-form-item>
        <el-form-item label="班主任" prop="headTeacherId">
          <el-select v-model="form.headTeacherId" clearable filterable style="width: 100%" placeholder="请选择教师">
            <el-option v-for="t in teachers" :key="t.id" :value="t.id" :label="`${t.realName}（${t.username}）`" />
          </el-select>
        </el-form-item>
        <el-form-item label="教室">
          <el-input v-model="form.classroom" maxlength="50" placeholder="选填，如：明德楼301" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">在读</el-radio>
            <el-radio :value="0">已毕业归档</el-radio>
          </el-radio-group>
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

    <!-- 学生名单 -->
    <el-drawer v-model="studentsVisible" :title="`${currentClass?.className || ''} 学生名单`" size="520px">
      <el-table :data="students" v-loading="studentsLoading" size="small">
        <el-table-column label="学号" prop="studentNo" width="110" />
        <el-table-column label="姓名" prop="realName" width="90" />
        <el-table-column label="性别" width="60">
          <template #default="{ row }">{{ row.gender === 1 ? '男' : row.gender === 2 ? '女' : '' }}</template>
        </el-table-column>
        <el-table-column label="手机号" prop="phone" />
        <el-table-column label="状态" width="70">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="plain">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
      <div class="text-sub" style="margin-top: 10px">共 {{ students.length }} 名学生；家长账号可在「账号管理」中查看</div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi, commonApi } from '@/api'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'

const { list, total, loading, query, load, search } = usePaging(
  (q) => adminApi.classes({ page: q.page, size: q.size, gradeName: q.gradeName || undefined, keyword: q.keyword || undefined }),
  { gradeName: '', keyword: '' }
)

const teachers = ref([])
const grades = ref([])

onMounted(async () => {
  load()
  try {
    const [t, c] = await Promise.all([commonApi.teachers(), commonApi.classes()])
    teachers.value = t || []
    grades.value = [...new Set(['高一', '高二', '高三', ...(c || []).map((x) => x.gradeName)])].filter(Boolean)
  } catch (e) {
    // 错误提示已统一处理
  }
})

const editVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const form = reactive({ id: null, className: '', gradeName: '', classNo: 1, enrollmentYear: new Date().getFullYear(), headTeacherId: null, classroom: '', status: 1, remark: '' })

const rules = {
  gradeName: [{ required: true, message: '请选择年级', trigger: 'change' }],
  classNo: [{ required: true, message: '请输入班号', trigger: 'change' }],
  enrollmentYear: [{ required: true, message: '请输入入学年份', trigger: 'change' }],
  className: [{ required: true, message: '请输入班级名称', trigger: 'blur' }]
}

function autoName() {
  if (form.gradeName && form.classNo) form.className = `${form.gradeName}(${form.classNo})班`
}

function openEdit(row) {
  Object.assign(form, {
    id: null,
    className: '',
    gradeName: grades.value[0] || '',
    classNo: 1,
    enrollmentYear: new Date().getFullYear(),
    headTeacherId: null,
    classroom: '',
    status: 1,
    remark: ''
  })
  if (row) Object.assign(form, row)
  editVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await adminApi.saveClass(form.id, form)
    ElMessage.success('班级已保存')
    editVisible.value = false
    load()
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除班级「${row.className}」吗？仍有学生或任课安排的班级不能删除。`, '提示', { type: 'warning' })
    await adminApi.removeClass(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    // 取消或失败
  }
}

const studentsVisible = ref(false)
const studentsLoading = ref(false)
const students = ref([])
const currentClassId = ref(null)
const currentClass = computed(() => list.value.find((c) => c.id === currentClassId.value) || null)

async function openStudents(row) {
  currentClassId.value = row.id
  students.value = []
  studentsVisible.value = true
  studentsLoading.value = true
  try {
    students.value = (await adminApi.classStudents(row.id)) || []
  } catch (e) {
    students.value = []
  } finally {
    studentsLoading.value = false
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
.class-name {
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
</style>
