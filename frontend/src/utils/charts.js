/**
 * ECharts 通用配置生成器：统一配色、坐标轴与提示样式，页面只需传入数据。
 */
export const COLORS = ['#3a6ff8', '#22a06b', '#e6a23c', '#f56c6c', '#8e6bf0', '#13c2c2', '#eb2f96']

const AXIS_LABEL = { color: '#6b7a90', fontSize: 12 }
const SPLIT_LINE = { lineStyle: { color: '#eef1f6' } }

/**
 * 柱状图 / 折线图（可混排）
 * @param names  x 轴类目
 * @param series [{ name, data, type?: 'bar' | 'line' }]
 */
export function barOption({ names, series, stacked = false, yName = '' }) {
  return {
    color: COLORS,
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    // 只有一个数据系列时不显示图例
    legend: series.length > 1 ? { top: 0, right: 0, itemWidth: 12, itemHeight: 8 } : undefined,
    grid: { left: 8, right: 12, top: series.length > 1 ? 44 : 24, bottom: 4, containLabel: true },
    xAxis: {
      type: 'category',
      data: names,
      axisLine: { lineStyle: { color: '#d9dee8' } },
      axisLabel: { ...AXIS_LABEL, interval: 0, rotate: names.length > 8 ? 32 : 0, margin: 10 }
    },
    yAxis: { type: 'value', name: yName, nameTextStyle: { color: '#6b7a90' }, axisLabel: AXIS_LABEL, splitLine: SPLIT_LINE },
    series: series.map((s) => ({
      name: s.name,
      type: s.type || 'bar',
      data: s.data,
      stack: stacked ? 'total' : undefined,
      barMaxWidth: 36,
      smooth: true,
      symbolSize: 7,
      areaStyle: s.area ? { opacity: 0.12 } : undefined,
      // s.color 可为颜色值或函数（用于个别柱子高亮）
      itemStyle: {
        ...(s.type && s.type !== 'bar' ? {} : { borderRadius: [4, 4, 0, 0] }),
        ...(s.color ? { color: s.color } : {})
      }
    }))
  }
}

/** 折线图（barOption 的别名，默认 series 为折线） */
export function lineOption({ names, series, yName = '' }) {
  const option = barOption({
    names,
    yName,
    series: series.map((s) => ({ type: 'line', area: false, ...s }))
  })
  return option
}

/** 环形饼图：data = [{ name, value }] */
export function pieOption(data, { center = ['50%', '44%'] } = {}) {
  return {
    color: COLORS,
    tooltip: { trigger: 'item', formatter: '{b}：{c}（{d}%）' },
    legend: { bottom: 0, left: 'center', itemWidth: 10, itemHeight: 10, textStyle: { color: '#6b7a90', fontSize: 12 } },
    series: [
      {
        type: 'pie',
        radius: ['42%', '68%'],
        center,
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        emphasis: { label: { show: true, fontSize: 14, fontWeight: 600, formatter: '{b}\n{c}' } },
        data
      }
    ]
  }
}

/** 雷达图：indicators = [{ name, max }]；series = [{ name, value: [] }] */
export function radarOption(indicators, series) {
  return {
    color: COLORS,
    tooltip: { trigger: 'item' },
    legend: { top: 0, right: 0, itemWidth: 12, itemHeight: 8 },
    radar: {
      indicator: indicators,
      radius: '62%',
      center: ['50%', '54%'],
      axisName: { color: '#6b7a90', fontSize: 12 },
      splitArea: { areaStyle: { color: ['#fff', '#f7f9fc'] } },
      splitLine: { lineStyle: { color: '#e3e8f0' } },
      axisLine: { lineStyle: { color: '#e3e8f0' } }
    },
    series: [
      {
        type: 'radar',
        symbolSize: 5,
        areaStyle: { opacity: 0.2 },
        data: series
      }
    ]
  }
}
