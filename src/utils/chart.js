// @author skye17
// 图表基础样式：沿用旧版配色（深蓝 / 橙黄 / 绿 / 橙 / 红）
// 页面在 computed 里展开这些配置即可，无需各自调 ECharts 细节
export const CHART_COLORS = ['#003366', '#FFB800', '#00B42A', '#FF7A45', '#F53F3F']

export const axisLabel = { color: '#86909C', fontSize: 12 }

export const axisLine = { lineStyle: { color: '#E5E6EB' } }

export const splitLine = { lineStyle: { color: '#F2F3F5' } }

export const tooltip = {
    backgroundColor: '#ffffff',
    borderColor: '#E5E6EB',
    borderWidth: 1,
    textStyle: { color: '#1D2129', fontSize: 12 },
    extraCssText: 'box-shadow: 0 8px 20px rgba(26,35,126,.08);'
}

/** 直角坐标系通用网格 */
export function grid(left = 44, right = 20, top = 24, bottom = 28) {
    return { left, right, top, bottom, containLabel: true }
}

/** 类目轴 */
export function categoryAxis(data) {
    return { type: 'category', data, axisLabel, axisLine, axisTick: { show: false } }
}

/** 数值轴 */
export function valueAxis(options = {}) {
    return { type: 'value', axisLabel, splitLine, ...options }
}
