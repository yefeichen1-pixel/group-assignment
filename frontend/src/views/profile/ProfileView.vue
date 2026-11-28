<template>
  <div class="page">
    <PageHeader title="个人中心" description="管理您的个人资料与登录密码" />

    <el-row :gutter="16">
      <el-col :xs="24" :md="9" :lg="8">
        <div class="card profile-card">
          <el-upload :show-file-list="false" :http-request="uploadAvatar" accept="image/*" class="avatar-upload">
            <span class="avatar-name big" :style="{ background: !form.avatar ? avatarColor(store.displayName) : 'transparent' }">
              <img v-if="form.avatar" :src="form.avatar" class="avatar-img" alt="头像" />
              <span v-else>{{ initials(store.displayName) }}</span>
            </span>
            <span class="camera"><el-icon><Camera /></el-icon></span>
          </el-upload>
          <div class="name">{{ store.displayName }}</div>
          <el-tag :type="ROLE[store.role]?.type" effect="light" round>{{ store.roleLabel }}</el-tag>

          <el-descriptions :column="1" border class="mt-16 info-list">
            <el-descriptions-item label="登录账号">{{ store.user?.username }}</el-descriptions-item>
            <el-descriptions-item v-if="store.user?.studentNo" label="学号">{{ store.user.studentNo }}</el-descriptions-item>
            <el-descriptions-item v-if="store.user?.className" label="所属班级">{{ store.user.className }}</el-descriptions-item>
            <el-descriptions-item v-if="store.isParent" label="关联学生">{{ store.user?.studentName }}</el-descriptions-item>
            <el-descriptions-item label="最后登录">{{ store.user?.lastLoginTime || '本次为首次登录' }}</el-descriptions-item>
          </el-descriptions>
        </div>
      </el-col>

      <el-col :xs="24" :md="15" :lg="16">
        <div class="card">
          <div class="card-title">基本资料</div>
          <el-form ref="profileRef" :model="form" :rules="profileRules" label-width="90px" style="max-width: 460px">
            <el-form-item label="姓名">{{ store.displayName }}</el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="用于接收重要提醒" maxlength="11" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="请输入邮箱" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存修改</el-button>
            </el-form-item>
          </el-form>
        </div>

        <div class="card">
          <div class="card-title">修改密码</div>
          <el-form ref="pwdRef" :model="pwd" :rules="pwdRules" label-width="90px" style="max-width: 460px">
            <el-form-item label="原密码" prop="oldPassword">
              <el-input v-model="pwd.oldPassword" type="password" show-password placeholder="请输入原密码" />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="pwd.newPassword" type="password" show-password placeholder="6-20 位，建议包含字母和数字" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="pwd.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingPwd" @click="changePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi, fileApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { initials, avatarColor } from '@/utils/format'
import { ROLE } from '@/utils/dict'
import PageHeader from '@/components/PageHeader.vue'

const store = useUserStore()
const router = useRouter()
const profileRef = ref(null)
const pwdRef = ref(null)
const savingProfile = ref(false)
const savingPwd = ref(false)

const form = reactive({ phone: '', email: '', avatar: '' })
const pwd = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const profileRules = {
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ pattern: /^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/, message: '邮箱格式不正确', trigger: 'blur' }]
}

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwd.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

onMounted(() => {
  form.phone = store.user?.phone || ''
  form.email = store.user?.email || ''
  form.avatar = store.user?.avatar || ''
})

async function saveProfile() {
  await profileRef.value.validate()
  savingProfile.value = true
  try {
    await authApi.updateProfile({ phone: form.phone, email: form.email, avatar: form.avatar })
    await store.fetchMe()
    ElMessage.success('资料保存成功')
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingProfile.value = false
  }
}

async function uploadAvatar({ file }) {
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('头像不能超过 5MB')
    return
  }
  try {
    const data = await fileApi.upload(file)
    form.avatar = data.url
    await authApi.updateProfile({ phone: form.phone, email: form.email, avatar: data.url })
    await store.fetchMe()
    ElMessage.success('头像更新成功')
  } catch (e) {
    // 错误提示已统一处理
  }
}

async function changePassword() {
  await pwdRef.value.validate()
  savingPwd.value = true
  try {
    await authApi.changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    // 修改密码后后端会使旧令牌立即失效，这里主动退出并回到登录页
    store.logout()
    ElMessage.success('密码修改成功，请使用新密码重新登录')
    router.replace('/login')
  } catch (e) {
    // 错误提示已统一处理
  } finally {
    savingPwd.value = false
  }
}
</script>

<style scoped>
.profile-card {
  text-align: center;
  padding: 28px 20px;
}
.avatar-upload {
  display: inline-block;
  position: relative;
  cursor: pointer;
}
.avatar-name.big {
  width: 88px;
  height: 88px;
  font-size: 34px;
}
.avatar-img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}
.camera {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #fff;
  color: var(--el-color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
}
.name {
  font-size: 20px;
  font-weight: 700;
  margin: 12px 0 8px;
}
.info-list {
  text-align: left;
}
</style>
