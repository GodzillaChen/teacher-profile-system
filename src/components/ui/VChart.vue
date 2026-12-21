<script setup>
// @author skye17
// ECharts 图表封装：统一初始化、更新、自适应与销毁
// 主题色也在这里收口，页面只传业务数据，不重复写字号与线色
// echarts 通过 loadECharts() 按需加载，避免打首屏主包
//
// 结构说明：外层容器交给 Vue 管布局，内层 ref 容器只给 ECharts 插 DOM。
// 不能把 loading 的 v-if 和 ECharts 的挂载点放在同一个元素里——
// ECharts 会往挂载点里 append 自己的 div/canvas，Vue 再 patch 这个元素的
// v-if 兄弟节点时会拿到失效的锚点，报 "insertBefore of null"。
import { onActivated, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { loadECharts } from '@/utils/echarts'

const props = defineProps({
    option: { type: Object, required: true },
    height: { type: String, default: '300px' }
})

const el = ref(null)
const loading = ref(false)
let chart = null
let observer = null

function resize() {
    if (chart) chart.resize()
}

// 空配置不渲染，避免空 radar.indicator 导致 ECharts 报错
function apply(opt) {
    if (chart && opt && opt.series) chart.setOption(opt, true)
}

onMounted(async () => {
    loading.value = true
    try {
        const echarts = await loadECharts()
        // 组件可能在加载完成前已被销毁，兜底判断
        if (!el.value) return
        chart = echarts.init(el.value)
        apply(props.option)
        window.addEventListener('resize', resize)
        // 侧栏收起、窗口分屏等只改变容器宽度时不会触发 window.resize，
        // 这里监听容器本身，保证任何分辨率下图表都铺满卡片
        if (typeof ResizeObserver !== 'undefined') {
            observer = new ResizeObserver(resize)
            observer.observe(el.value)
        }
    } finally {
        loading.value = false
    }
})

watch(() => props.option, apply, { deep: true })

// KeepAlive 页面切回来时容器尺寸可能已变化
onActivated(resize)

onBeforeUnmount(() => {
    window.removeEventListener('resize', resize)
    if (observer) {
        observer.disconnect()
        observer = null
    }
    if (chart) {
        chart.dispose()
        chart = null
    }
})
</script>

<template>
  <div
    class="vchart"
    :style="{ '--chart-height': height }"
  >
    <div
      v-if="loading"
      class="empty"
      style="position: absolute; inset: 0; z-index: 1"
    >
      <div class="hint">
        图表加载中…
      </div>
    </div>
    <div
      ref="el"
      style="position: absolute; inset: 0"
    />
  </div>
</template>
