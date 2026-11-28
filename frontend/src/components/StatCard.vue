<template>
  <div class="stat-card" :class="{ clickable: !!to }" @click="onClick">
    <div class="icon" :style="{ background: color + '1f', color }">
      <el-icon :size="24"><component :is="icon" /></el-icon>
    </div>
    <div class="info">
      <div class="value">
        {{ value }}<span v-if="unit" class="unit">{{ unit }}</span>
      </div>
      <div class="label">{{ title }}</div>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

const props = defineProps({
  title: { type: String, required: true },
  value: { type: [String, Number], default: '-' },
  unit: { type: String, default: '' },
  icon: { type: String, default: 'DataLine' },
  color: { type: String, default: '#3a6ff8' },
  /** 点击跳转地址 */
  to: { type: String, default: '' }
})

const router = useRouter()
function onClick() {
  if (props.to) router.push(props.to)
}
</script>

<style scoped>
.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  background: #fff;
  border-radius: 12px;
  padding: 18px 20px;
  box-shadow: 0 1px 3px rgba(31, 45, 61, 0.06);
  transition: transform 0.2s, box-shadow 0.2s;
  height: 100%;
}
.stat-card.clickable {
  cursor: pointer;
}
.stat-card.clickable:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 16px rgba(31, 45, 61, 0.1);
}
.icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.info {
  min-width: 0;
}
.value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--hsp-text-main);
}
.unit {
  font-size: 13px;
  font-weight: normal;
  color: var(--hsp-text-sub);
  margin-left: 4px;
}
.label {
  font-size: 13px;
  color: var(--hsp-text-sub);
  margin-top: 4px;
  white-space: nowrap;
}

/* 手机端：缩小图标与数字，避免卡片内文字换行 */
@media (max-width: 768px) {
  .stat-card {
    gap: 10px;
    padding: 12px 12px;
  }
  .icon {
    width: 38px;
    height: 38px;
    border-radius: 10px;
  }
  .value {
    font-size: 20px;
  }
  .label {
    font-size: 12px;
  }
}
</style>
