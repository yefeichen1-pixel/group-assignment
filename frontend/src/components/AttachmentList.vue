<template>
  <div v-if="files && files.length" class="attachment-list">
    <div v-for="(file, index) in files" :key="file.url + index" class="attachment-item">
      <el-icon class="file-icon" :size="16"><component :is="fileIcon(file.name)" /></el-icon>
      <a :href="file.url" target="_blank" :download="file.name" class="file-name ellipsis" :title="file.name">
        {{ file.name }}
      </a>
      <span v-if="file.size" class="file-size">{{ fileSize(file.size) }}</span>
      <el-icon v-if="removable" class="remove" @click="$emit('remove', index)"><Close /></el-icon>
    </div>
  </div>
</template>

<script setup>
import { fileIcon, fileSize } from '@/utils/format'

defineProps({
  files: { type: Array, default: () => [] },
  removable: { type: Boolean, default: false }
})
defineEmits(['remove'])
</script>

<style scoped>
.attachment-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.attachment-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
  padding: 4px 10px;
  border-radius: 6px;
  background: #f4f6fb;
  font-size: 13px;
}
.file-icon {
  color: var(--el-color-primary);
  flex-shrink: 0;
}
.file-name {
  color: var(--hsp-text-main);
  max-width: 260px;
}
.file-name:hover {
  color: var(--el-color-primary);
  text-decoration: underline;
}
.file-size {
  color: var(--hsp-text-sub);
  font-size: 12px;
}
.remove {
  cursor: pointer;
  color: var(--hsp-text-sub);
  margin-left: 2px;
}
.remove:hover {
  color: var(--el-color-danger);
}
</style>
