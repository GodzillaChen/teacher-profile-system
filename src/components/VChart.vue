<script setup>
// @author skye17
// ECharts 图表封装组件（替代原 HTML 里分散的 initXxxChart() 函数）
// 用法：<VChart :option="图表配置对象" height="300px" />
// 统一处理图表的：初始化 → 渲染 → 数据更新 → 窗口缩放自适应 → 组件卸载时销毁
import * as echarts from 'echarts'
import { onMounted, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
    option: { type: Object, required: true },   // ECharts 配置项（雷达图/饼图/柱状图等通用）
    height: { type: String, default: '300px' }  // 图表容器高度
})

const el = ref(null)  // 模板中 ref="el" 的容器 DOM，用于 echarts.init
let chart = null      // echarts 实例：无需参与视图渲染，用普通变量即可

// 浏览器窗口尺寸变化时，让图表自适应新的宽度（对应原 HTML 的 window resize 监听）
function resize() {
    if (chart) chart.resize()
}

// 统一渲染入口：配置为空（数据还没加载回来）时不 setOption，
// 否则 ECharts 会对空 radar.indicator 等结构报错（如 Cannot read properties of undefined 'push'）
function safeSetOption(opt) {
    if (chart && opt && opt.series) chart.setOption(opt)
}

// 组件挂载后：初始化图表并渲染第一次配置
onMounted(() => {
    chart = echarts.init(el.value)
    safeSetOption(props.option)
    window.addEventListener('resize', resize)
})

// option 变化时更新图表（deep: true 深度监听配置对象内部的变化）
watch(() => props.option, (opt) => {
    safeSetOption(opt)
}, { deep: true })

// 组件卸载前清理：移除 resize 监听、销毁 echarts 实例，防止内存泄漏
onBeforeUnmount(() => {
    window.removeEventListener('resize', resize)
    if (chart) {
        chart.dispose()
        chart = null
    }
})
</script>

<template>
    <div ref="el" :style="{ height }"></div>
</template>
