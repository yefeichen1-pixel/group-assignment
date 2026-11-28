<template>
  <div ref="el" class="base-chart" :style="{ height, width }"></div>
</template>

<script setup>
// 按需引入 ECharts（只打包用到的图表与组件，显著减小体积）
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart, RadarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent, RadarComponent, TitleComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

echarts.use([BarChart, LineChart, PieChart, RadarChart, GridComponent, TooltipComponent, LegendComponent, RadarComponent, TitleComponent, CanvasRenderer])

const props = defineProps({
  /** ECharts 配置项 */
  option: { type: Object, default: null },
  height: { type: String, default: '320px' },
  width: { type: String, default: '100%' },
  empty: { type: Boolean, default: false }
})

const el = ref(null)
let chart = null
let observer = null

function render() {
  if (!chart) return
  if (props.empty) {
    chart.clear()
    chart.setOption({
      title: {
        text: '暂无数据',
        left: 'center',
        top: 'middle',
        textStyle: { color: '#9aa5b8', fontSize: 14, fontWeight: 'normal' }
      }
    })
    return
  }
  if (props.option) chart.setOption(props.option, true)
}

onMounted(() => {
  chart = echarts.init(el.value)
  observer = new ResizeObserver(() => chart && chart.resize())
  observer.observe(el.value)
  render()
})

onBeforeUnmount(() => {
  observer && observer.disconnect()
  chart && chart.dispose()
  chart = null
})

watch(() => props.option, render, { deep: true })
watch(() => props.empty, render)
</script>

<style scoped>
.base-chart {
  min-height: 200px;
}
</style>
