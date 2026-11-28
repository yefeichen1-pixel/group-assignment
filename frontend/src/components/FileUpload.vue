<template>
  <div class="file-upload">
    <el-upload
      :show-file-list="false"
      :http-request="doUpload"
      :before-upload="beforeUpload"
      :accept="accept"
      multiple
    >
      <el-button icon="Upload" :loading="uploading">点击上传</el-button>
      <span class="tip">{{ tip }}</span>
    </el-upload>
    <AttachmentList :files="modelValue" removable style="margin-top: 8px" @remove="remove" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fileApi } from '@/api'
import AttachmentList from './AttachmentList.vue'

const props = defineProps({
  /** 附件数组：[{ name, url, size }] */
  modelValue: { type: Array, default: () => [] },
  limit: { type: Number, default: 5 },
  maxSizeMB: { type: Number, default: 20 },
  accept: { type: String, default: '' },
  tip: { type: String, default: '支持文档 / 图片 / 音视频，单个不超过 20MB' }
})
const emit = defineEmits(['update:modelValue'])

const uploading = ref(false)

function beforeUpload(file) {
  if (props.modelValue.length >= props.limit) {
    ElMessage.warning(`最多上传 ${props.limit} 个附件`)
    return false
  }
  if (file.size > props.maxSizeMB * 1024 * 1024) {
    ElMessage.warning(`文件「${file.name}」超过 ${props.maxSizeMB}MB`)
    return false
  }
  return true
}

async function doUpload({ file }) {
  uploading.value = true
  try {
    const data = await fileApi.upload(file)
    emit('update:modelValue', [...props.modelValue, data])
  } catch (e) {
    // 错误提示已在请求拦截器中统一处理
  } finally {
    uploading.value = false
  }
}

function remove(index) {
  const list = [...props.modelValue]
  list.splice(index, 1)
  emit('update:modelValue', list)
}
</script>

<style scoped>
.tip {
  margin-left: 10px;
  font-size: 12px;
  color: var(--hsp-text-sub);
}
</style>
