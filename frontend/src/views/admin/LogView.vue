<template>
  <div class="page">
    <PageHeader title="操作日志" description="记录用户登录与各项关键操作，便于审计追溯" />

    <div class="card table-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="账号 / 姓名" clearable style="width: 180px" @keyup.enter="search" @clear="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.module" placeholder="全部模块" clearable style="width: 140px" @change="search">
          <el-option v-for="m in modules" :key="m" :value="m" :label="m" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 260px"
          @change="onDateChange"
        />
        <el-button icon="Refresh" circle @click="load" />
      </div>

      <el-table :data="list" :empty-text="'暂无日志'" v-loading="loading" size="small">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="expand">
              <div><span class="label">请求：</span>{{ row.method }}</div>
              <div v-if="row.params"><span class="label">参数：</span><code>{{ row.params }}</code></div>
              <div v-if="row.errorMsg" class="text-danger"><span class="label">失败原因：</span>{{ row.errorMsg }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作时间" prop="createdTime" width="170" />
        <el-table-column label="操作人" width="160">
          <template #default="{ row }">
            <div>{{ row.realName || '—' }}</div>
            <div class="text-sub">{{ row.username }}</div>
          </template>
        </el-table-column>
        <el-table-column label="模块" prop="module" width="110" />
        <el-table-column label="操作" prop="operation" min-width="150" />
        <el-table-column label="结果" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'" size="small" effect="plain">
              {{ row.result === 'SUCCESS' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="失败原因" prop="errorMsg" min-width="200" show-overflow-tooltip />
        <el-table-column label="耗时" width="90" align="center">
          <template #default="{ row }">{{ row.costMs == null ? '—' : row.costMs + ' ms' }}</template>
        </el-table-column>
        <el-table-column label="IP 地址" prop="ip" width="130" />
      </el-table>

      <div class="pager">
        <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { adminApi } from '@/api'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'

const modules = [
  '登录管理', '个人中心', '文件管理', '通知管理', '通知中心', '作业管理', '成绩管理', '考试管理',
  '请假管理', '成长档案', '互动留言', '账号管理', '班级管理', '科目管理', '学期管理', '任课管理'
]

const { list, total, loading, query, load, search } = usePaging(
  (q) =>
    adminApi.logs({
      page: q.page,
      size: q.size,
      keyword: q.keyword || undefined,
      module: q.module || undefined,
      startDate: q.startDate || undefined,
      endDate: q.endDate || undefined
    }),
  { keyword: '', module: '', startDate: '', endDate: '' }
)

const dateRange = ref([])

onMounted(load)

function onDateChange(val) {
  query.startDate = val?.[0] || ''
  query.endDate = val?.[1] || ''
  search()
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.expand {
  padding: 6px 48px;
  line-height: 2;
  font-size: 13px;
}
.label {
  color: var(--hsp-text-sub);
}
code {
  word-break: break-all;
  white-space: pre-wrap;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
