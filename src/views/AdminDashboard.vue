<script setup>
// @author skye17
// 校级管理端 - 全校师资总看板
// 数据来源：GET /api/dept/stats（不传部门 = 全校聚合），所有指标均由真实评分计算，无演示数据
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref } from 'vue'
import { getDimensions } from '../api/meta.js'
import { getDeptStats } from '../api/dept.js'

// 五个维度名称：默认值兜底，进入页面后从 /api/dimensions 拉取覆盖
const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
const stats = ref(null)
const loadError = ref('')

onMounted(async () => {
    try { dimensions.value = await getDimensions() } catch (e) { /* 拉取失败保留默认值 */ }
    try {
        stats.value = await getDeptStats() // 全校统计
    } catch (e) {
        loadError.value = e.message
    }
})

const teacherCount = computed(() => Number(stats.value?.teacherCount) || 0)
const deptCount = computed(() => new Set((stats.value?.teachers || []).map(t => t.dept)).size)
const passRate = computed(() => percent(stats.value?.passCount, teacherCount.value))
const excellentRate = computed(() => percent(stats.value?.excellentCount, teacherCount.value))
const warnCount = computed(() =>
    (stats.value?.heavy || 0) + (stats.value?.medium || 0) + (stats.value?.light || 0))

function percent(part, total) {
    if (!total) return '0.0%'
    return ((Number(part) || 0) / total * 100).toFixed(1) + '%'
}

// 图表一：全校平均能力雷达图（取后端五维全校均分）
const radarOption = computed(() => ({
    radar: {
        indicator: dimensions.value.map(d => ({ name: d, max: 100 })),
        radius: '65%'
    },
    series: [{
        type: 'radar',
        data: [{
            value: dimensions.value.map(d => {
                const row = (stats.value?.avgScores || []).find(s => s.dim === d)
                return row ? Number(row.schoolAvg ?? row.deptAvg ?? 0) : 0
            }),
            areaStyle: { color: 'rgba(0,51,102,0.15)' },
            lineStyle: { color: '#003366', width: 2 }
        }]
    }]
}))

// 图表二：能力等级占比（优秀 >=85 / 良好 70~85 / 待提升 <70）
const pieOption = computed(() => {
    const total = teacherCount.value
    const excellent = Number(stats.value?.excellentCount) || 0
    const pass = Number(stats.value?.passCount) || 0
    const good = Math.max(pass - excellent, 0)
    const weak = Math.max(total - pass, 0)
    return {
        tooltip: { trigger: 'item' },
        series: [{
            type: 'pie',
            radius: ['50%', '70%'],
            data: [
                { value: excellent, name: '优秀', itemStyle: { color: '#00B42A' } },
                { value: good, name: '良好', itemStyle: { color: '#003366' } },
                { value: weak, name: '待提升', itemStyle: { color: '#F53F3F' } }
            ],
            label: { formatter: '{b}\n{d}%' }
        }]
    }
})

// 图表三：各部门综合得分横向条形图（按部门教师明细计算平均综合分，第一名排最上）
const rankOption = computed(() => {
    const groups = {}
    ;(stats.value?.teachers || []).forEach(t => {
        const d = t.dept || '未分配'
        if (!groups[d]) groups[d] = []
        groups[d].push(Number(t.total) || 0)
    })
    const rows = Object.entries(groups)
        .map(([d, list]) => ({
            d,
            avg: list.reduce((a, b) => a + b, 0) / list.length
        }))
        .sort((a, b) => b.avg - a.avg) // 降序：ECharts 类目轴第一个在最下方，降序后第一名在最上方
    return {
        grid: { left: 110, right: 50, top: 10, bottom: 20 },
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'value', max: 100 },
        yAxis: { type: 'category', data: rows.map(r => r.d), axisLine: { show: false }, axisTick: { show: false } },
        series: [{
            type: 'bar',
            data: rows.map(r => Number(r.avg.toFixed(1))),
            itemStyle: { color: '#003366' },
            barWidth: 18,
            label: { show: true, position: 'right', formatter: '{c}分' }
        }]
    }
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">全校师资总看板</h2>
        <p class="text-gray-500 text-sm mt-1">数据实时汇总自教师评分与教科研、课时等业务数据</p>
        <p v-if="loadError" class="text-danger text-sm mt-1">{{ loadError }}</p>
    </div>
    <div class="grid grid-cols-4 gap-4 mb-5">
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">青年教师总数</div>
            <div class="text-3xl font-bold text-primary">{{ teacherCount }}</div>
            <div class="text-xs text-gray-400 mt-1">覆盖 {{ deptCount }} 个部门</div>
        </div>
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">综合达标率</div>
            <div class="text-3xl font-bold text-success">{{ passRate }}</div>
            <div class="text-xs text-gray-400 mt-1">达标 {{ stats?.passCount || 0 }} 人（综合分≥70）</div>
        </div>
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">优秀率</div>
            <div class="text-3xl font-bold">{{ excellentRate }}</div>
            <div class="text-xs text-gray-400 mt-1">{{ stats?.excellentCount || 0 }} 人优秀（综合分≥85）</div>
        </div>
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">预警总人次</div>
            <div class="text-3xl font-bold text-danger">{{ warnCount }}</div>
            <div class="text-xs text-gray-400 mt-1">
                重度 {{ stats?.heavy || 0 }} · 中度 {{ stats?.medium || 0 }} · 轻度 {{ stats?.light || 0 }}
            </div>
        </div>
    </div>
    <div class="grid grid-cols-3 gap-5 mb-5">
        <div class="card col-span-2">
            <div class="font-medium text-gray-800 mb-3">全校能力分布雷达</div>
            <VChart :option="radarOption" height="300px" />
        </div>
        <div class="card">
            <div class="font-medium text-gray-800 mb-3">能力等级占比</div>
            <VChart :option="pieOption" height="300px" />
        </div>
    </div>
    <div class="card">
        <div class="font-medium text-gray-800 mb-3">各部门综合得分排名</div>
        <VChart :option="rankOption" height="280px" />
    </div>
</template>
