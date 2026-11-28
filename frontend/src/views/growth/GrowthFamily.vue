<template>
  <div class="page" v-loading="loading">
    <PageHeader :title="store.isParent ? '孩子的成长档案' : '我的成长档案'" :description="`${overview?.student?.realName || ''} · ${overview?.student?.className || ''} · 全面记录品德、学业、身心、艺术、实践与荣誉`" />

    <template v-if="overview">
      <el-row :gutter="16">
        <el-col :xs="24" :lg="9">
          <div class="card">
            <div class="card-title">成长维度分布 <span class="sub">共 {{ overview.totalRecords }} 条记录</span></div>
            <BaseChart :option="radarChartOption" :empty="!overview.totalRecords" height="330px" />
          </div>
        </el-col>
        <el-col :xs="24" :lg="15">
          <div class="card">
            <div class="card-title">学期评语 <span class="sub">班主任撰写</span></div>
            <div v-if="overview.comments.length" class="comments">
              <div v-for="c in overview.comments" :key="c.id" class="comment-item">
                <div class="comment-head">
                  <b>{{ c.termName }}</b>
                  <span class="text-sub">{{ c.teacherName }} · {{ c.publishTime }}</span>
                </div>
                <div class="pre-wrap comment-text">{{ c.content }}</div>
              </div>
            </div>
            <el-empty v-else description="暂无学期评语" :image-size="70" />
          </div>
        </el-col>
      </el-row>

      <div class="card mt-16">
        <div class="card-title">
          <span>成长记录 <span class="sub">共 {{ total }} 条</span></span>
          <div class="flex gap-8">
            <el-select v-model="query.category" placeholder="全部维度" clearable style="width: 140px" @change="search">
              <el-option v-for="(v, k) in GROWTH_CATEGORY" :key="k" :value="k" :label="v.label" />
            </el-select>
            <el-select v-model="query.termId" placeholder="全部学期" clearable style="width: 210px" @change="search">
              <el-option v-for="t in terms" :key="t.id" :value="t.id" :label="t.termName" />
            </el-select>
          </div>
        </div>

        <el-timeline v-if="list.length" class="timeline">
          <el-timeline-item
            v-for="r in list"
            :key="r.id"
            :timestamp="r.recordDate"
            placement="top"
            :type="catType(r.category)"
            size="large"
            hollow
          >
            <div class="rec-card">
              <div class="rec-head">
                <DictTag :dict="GROWTH_CATEGORY" :value="r.category" />
                <b class="rec-title">{{ r.title }}</b>
              </div>
              <div class="pre-wrap rec-content">{{ r.content }}</div>
              <div class="rec-foot">
                <span class="text-sub">记录人：{{ r.recorderName }}</span>
                <AttachmentList v-if="r.attachments && r.attachments.length" :files="r.attachments" />
              </div>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else-if="!loading" description="暂无成长记录" />

        <div class="pager">
          <el-pagination layout="total, prev, pager, next" :total="total" v-model:current-page="query.page" :page-size="query.size" @current-change="load" />
        </div>
      </div>
    </template>
    <el-empty v-else-if="!loading" description="暂无成长档案" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { growthApi, commonApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { GROWTH_CATEGORY } from '@/utils/dict'
import { radarOption } from '@/utils/charts'
import { usePaging } from '@/composables/usePaging'
import PageHeader from '@/components/PageHeader.vue'
import BaseChart from '@/components/BaseChart.vue'
import DictTag from '@/components/DictTag.vue'
import AttachmentList from '@/components/AttachmentList.vue'

const store = useUserStore()
const overview = ref(null)
const terms = ref([])

const { list, total, loading, query, load, search } = usePaging(
  (q) => growthApi.records({ page: q.page, size: q.size, category: q.category || undefined, termId: q.termId || undefined }),
  { category: '', termId: null }
)

const radarChartOption = computed(() => {
  const counts = overview.value?.categoryCounts || []
  if (!counts.length || !overview.value.totalRecords) return null
  const max = Math.max(2, ...counts.map((c) => c.count))
  return radarOption(
    counts.map((c) => ({ name: c.label, max })),
    [{ name: '记录数', value: counts.map((c) => c.count) }]
  )
})

onMounted(async () => {
  try {
    const [o, t] = await Promise.all([growthApi.overview(), commonApi.terms()])
    overview.value = o
    terms.value = t || []
  } catch (e) {
    overview.value = null
  }
  load()
})

function catType(category) {
  return { MORAL: 'primary', ACADEMIC: 'success', HEALTH: 'warning', ART: 'danger', PRACTICE: 'info', HONOR: 'danger' }[category] || 'primary'
}
</script>

<style scoped>
.comments {
  max-height: 330px;
  overflow: auto;
}
.comment-item {
  border-bottom: 1px solid #f4f6fb;
  padding: 10px 4px;
}
.comment-item:last-child {
  border-bottom: none;
}
.comment-head {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 6px;
}
.comment-text {
  color: var(--hsp-text-main);
}
.timeline {
  padding: 10px 6px 0;
}
.rec-card {
  background: #f9faff;
  border: 1px solid #eef1f6;
  border-radius: 10px;
  padding: 12px 16px;
}
.rec-card:hover {
  border-color: var(--el-color-primary-light-7);
}
.rec-head {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 6px;
}
.rec-title {
  font-size: 15px;
}
.rec-content {
  color: var(--hsp-text-main);
}
.rec-foot {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
  margin-top: 8px;
  font-size: 13px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
