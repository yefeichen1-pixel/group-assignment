<template>
  <div class="login-page">
    <!-- 左侧品牌区 -->
    <div class="brand-panel">
      <div class="brand-content">
        <div class="brand-logo">
          <img src="/favicon.svg" alt="logo" />
          <span>家校协同智慧互通平台</span>
        </div>
        <h1>让学校、教师、学生、家长<br />信息互通，协同育人</h1>
        <p class="slogan">通知发布 · 学业查看 · 作业推送 · 请假审批 · 成长档案 · 互动留言</p>
        <div class="role-cards">
          <div v-for="r in roles" :key="r.title" class="role-card">
            <div class="role-icon" :style="{ background: r.color + '22', color: r.color }">
              <el-icon :size="22"><component :is="r.icon" /></el-icon>
            </div>
            <div>
              <div class="role-title">{{ r.title }}</div>
              <div class="role-desc">{{ r.desc }}</div>
            </div>
          </div>
        </div>
      </div>
      <div class="brand-footer">基于 Web 的高中家校协同智慧互通平台 · B/S 架构</div>
    </div>

    <!-- 右侧登录区 -->
    <div class="form-panel">
      <div class="login-card">
        <h2>欢迎登录</h2>
        <p class="sub">请使用学校分配的账号登录平台</p>
        <el-alert
          v-if="loginMessage"
          :title="loginMessage"
          type="warning"
          show-icon
          :closable="false"
          class="mb-12"
        />
        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="submit">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="账号" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="form.password" type="password" placeholder="密码" :prefix-icon="Lock" show-password />
          </el-form-item>
          <div class="flex-between mb-12">
            <el-checkbox v-model="remember">记住账号</el-checkbox>
            <span class="text-sub" style="font-size: 12px">忘记密码请联系学校管理员重置</span>
          </div>
          <el-button type="primary" class="login-btn" :loading="loading" @click="submit">登 录</el-button>
        </el-form>

        <div class="demo">
          <div class="demo-title">演示账号（密码均为 123456，点击快速填入）</div>
          <div class="demo-list">
            <span
              v-for="d in demos"
              :key="d.username"
              class="demo-tag"
              :class="{ active: form.username === d.username }"
              @click="fill(d)"
            >
              <el-icon><component :is="d.icon" /></el-icon>
              {{ d.label }} <b>{{ d.username }}</b>
            </span>
          </div>
        </div>
      </div>
      <div class="copyright">计算机与人工智能学院 · 课程设计作品</div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore, homeOf } from '@/stores/user'
import { LOGIN_MESSAGE_KEY } from '@/api/request'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const roles = [
  { title: '学校', desc: '统一管理账号、班级、考试与通知', icon: 'School', color: '#3a6ff8' },
  { title: '教师', desc: '发布通知、推送作业、录入成绩、审批请假', icon: 'EditPen', color: '#22a06b' },
  { title: '学生', desc: '查看成绩、提交作业、发起请假', icon: 'Reading', color: '#e6a23c' },
  { title: '家长', desc: '掌握孩子学业与成长，与教师随时沟通', icon: 'UserFilled', color: '#f56c6c' }
]

const demos = [
  { label: '管理员', username: 'admin', icon: 'OfficeBuilding' },
  { label: '班主任', username: 't001', icon: 'Avatar' },
  { label: '学生', username: 's20260101', icon: 'Reading' },
  { label: '家长', username: 'p20260101', icon: 'UserFilled' }
]

const REMEMBER_KEY = 'hsp_remember_username'
const formRef = ref(null)
const loading = ref(false)
const remember = ref(true)
const loginMessage = ref('')
const form = reactive({ username: '', password: '' })

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

onMounted(() => {
  const remembered = localStorage.getItem(REMEMBER_KEY)
  if (remembered) form.username = remembered
  loginMessage.value = sessionStorage.getItem(LOGIN_MESSAGE_KEY) || ''
  sessionStorage.removeItem(LOGIN_MESSAGE_KEY)
})

function fill(demo) {
  form.username = demo.username
  form.password = '123456'
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    const user = await store.login({ username: form.username.trim(), password: form.password })
    if (remember.value) localStorage.setItem(REMEMBER_KEY, form.username.trim())
    else localStorage.removeItem(REMEMBER_KEY)
    ElMessage.success(`欢迎回来，${user.realName}`)
    const redirect = route.query.redirect
    router.replace(redirect && typeof redirect === 'string' ? redirect : homeOf(user.role))
  } catch (e) {
    // 错误提示已在请求拦截器中统一处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100%;
  display: flex;
}

/* 品牌区 */
.brand-panel {
  flex: 1.15;
  background: linear-gradient(135deg, #1f2a44 0%, #2b4a8f 55%, #3a6ff8 100%);
  color: #fff;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 48px 64px;
  position: relative;
  overflow: hidden;
}
.brand-panel::after {
  content: '';
  position: absolute;
  right: -120px;
  bottom: -120px;
  width: 420px;
  height: 420px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.06);
}
.brand-content {
  position: relative;
  z-index: 1;
  margin: auto 0;
}
.brand-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 18px;
  font-weight: 600;
  margin-bottom: 40px;
}
.brand-logo img {
  width: 34px;
  height: 34px;
}
h1 {
  font-size: 34px;
  line-height: 1.45;
  margin: 0 0 16px;
  font-weight: 700;
}
.slogan {
  font-size: 15px;
  opacity: 0.85;
  margin-bottom: 36px;
}
.role-cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  max-width: 560px;
}
.role-card {
  display: flex;
  gap: 12px;
  align-items: center;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 12px;
  padding: 14px 16px;
  backdrop-filter: blur(4px);
}
.role-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.role-title {
  font-weight: 600;
  margin-bottom: 2px;
}
.role-desc {
  font-size: 12px;
  opacity: 0.8;
}
.brand-footer {
  position: relative;
  z-index: 1;
  font-size: 12px;
  opacity: 0.6;
}

/* 登录区 */
.form-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 32px;
  background: #f4f6fb;
}
.login-card {
  width: 100%;
  max-width: 400px;
  background: #fff;
  border-radius: 16px;
  padding: 36px 36px 28px;
  box-shadow: 0 10px 40px rgba(31, 45, 61, 0.08);
}
h2 {
  margin: 0 0 6px;
  font-size: 24px;
}
.sub {
  color: var(--hsp-text-sub);
  margin: 0 0 22px;
}
.login-btn {
  width: 100%;
  letter-spacing: 4px;
  height: 44px;
}
.demo {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px dashed #e3e8f0;
}
.demo-title {
  font-size: 12px;
  color: var(--hsp-text-sub);
  margin-bottom: 10px;
}
.demo-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.demo-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  padding: 5px 10px;
  border-radius: 14px;
  border: 1px solid #dde3ee;
  color: var(--hsp-text-sub);
  cursor: pointer;
  transition: all 0.15s;
}
.demo-tag b {
  color: var(--hsp-text-main);
  font-weight: 600;
}
.demo-tag:hover,
.demo-tag.active {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}
.demo-tag:hover b,
.demo-tag.active b {
  color: var(--el-color-primary);
}
.copyright {
  margin-top: 18px;
  font-size: 12px;
  color: var(--hsp-text-sub);
}

@media (max-width: 900px) {
  .brand-panel {
    display: none;
  }
}
</style>
