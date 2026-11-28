<template>
  <div class="page-header">
    <div class="left">
      <div class="title-row">
        <span class="bar"></span>
        <span class="title">{{ title }}</span>
      </div>
      <div v-if="description" class="description">{{ description }}</div>
    </div>
    <div class="actions"><slot /></div>
  </div>
</template>

<script setup>
defineProps({
  title: { type: String, default: '' },
  description: { type: String, default: '' }
})
</script>

<style scoped>
.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}
.title-row {
  display: flex;
  align-items: center;
}
.bar {
  width: 4px;
  height: 18px;
  border-radius: 2px;
  background: var(--el-color-primary);
  margin-right: 8px;
}
.title {
  font-size: 18px;
  font-weight: 600;
}
.description {
  color: var(--hsp-text-sub);
  font-size: 13px;
  margin-top: 4px;
  margin-left: 12px;
}
.actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
