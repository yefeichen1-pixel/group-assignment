<template>
  <el-tag :type="info.type" effect="light" size="small" disable-transitions>{{ info.label }}</el-tag>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  /** 字典对象：{ 编码: { label, type } } */
  dict: { type: Object, default: () => ({}) },
  value: { type: [String, Number], default: '' }
})

const info = computed(() => props.dict?.[props.value] || { label: props.value || '-', type: 'info' })
</script>
