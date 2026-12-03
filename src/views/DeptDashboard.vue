<script setup>
// @author skye17
// 部门管理端 - 部门师资大盘（真实数据版）
// 数据源：GET /api/dept/stats?dept=本部门（后端聚合：五维平均、等级分布、预警人数）
// 全部按当前部门管理员所属部门过滤，四个卡片与三张图表均为本部门真实统计
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { getDeptStats } from '../api/dept.js'

const stats = ref(null)   // 部门聚合数据（DeptStatsDTO）
const error = ref('')

const myDept = () => store.currentUser?.dept || ''

onMounted(async () => {
    try {
        stats.value = await getDeptStats(myDept())
    } catch (e) {
        error.value = e.message
    }
})

// 占比/比率统一取一位小数，除零保护
const pct = (a, b) => (b > 0 ? Math.round((a / b) * 1000) / 10 : 0)

// 卡片指标（依赖 stats，加载后自动更新）
const passRate = computed(() => pct(stats.value?.passCount || 0, stats.value?.teacherCount || 0))
const excellentRate = computed(() => pct(stats.value?.excellentCount || 0, stats.value?.teacherCount || 0))
const warnCount = computed(() => (stats.value?.heavy || 0) + (stats.value?.medium || 0) + (stats.value?.light || 0))

// 雷达图：本部门平均（实线）vs 全校平均（黄色虚线）；数据未加载时返回空 series 避免图表报错
const radarOption = computed(() => {
    const dims = stats.value?.avgScores || []
    if (!dims.length) return { series: [] }
    return {
        radar: {
            indicator: dims.map(d => ({ name: d.dim, max: 100 })),
            radius: '65%',
            axisName: { fontSize: 11 }
        },
        legend: { data: ['本部门平均', '全校平均'], bottom: 0, textStyle: { fontSize: 11 } },
        series: [{
            type: 'radar',
            data: [
                { value: dims.map(d => d.deptAvg ?? 0), name: '本部门平均', areaStyle: { color: 'rgba(0,51,102,0.15)' }, lineStyle: { color: '#003366' } },
                { value: dims.map(d => d.schoolAvg ?? 0), name: '全校平均', lineStyle: { color: '#FFB800', type: 'dashed' } }
            ]
        }]
    }
})

// 环形图：优秀 / 良好 / 待提升 人数占比（真实等级分布）；数据未加载时返回空 series
const pieOption = computed(() => {
    const s = stats.value
    if (!s) return { series: [] }
    const excellent = s.excellentCount || 0
    const good = Math.max(0, (s.passCount || 0) - excellent)
    const improve = Math.max(0, s.teacherCount - (s.passCount || 0))
    return {
        series: [{
            type: 'pie',
            radius: ['50%', '70%'],
            data: [
                { value: excellent, name: '优秀', itemStyle: { color: '#00B42A' } },
                { value: good, name: '良好', itemStyle: { color: '#003366' } },
                { value: improve, name: '待提升', itemStyle: { color: '#F53F3F' } }
            ],
            label: { fontSize: 12 }
        }]
    }
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">部门师资大盘</h2>
        <p class="text-gray-500 text-sm mt-1">{{ myDept() }} · 2025-2026学年 第二学期（本部门真实数据）</p>
    </div>

    <div v-if="error" class="card text-sm text-red-600 mb-4">{{ error }}</div>

    <!-- 四个核心卡片：真实统计，占比相对全校教师数 -->
    <div class="grid grid-cols-4 gap-4 mb-5">
        <div class="card"><div class="text-gray-500 text-sm mb-1">青年教师总数</div><div class="text-3xl font-bold text-primary">{{ stats?.teacherCount ?? '-' }}</div><div class="text-xs text-gray-400 mt-1">占全校教师 {{ pct(stats?.teacherCount || 0, stats?.schoolTeacherCount || 0) }}%</div></div>
        <div class="card"><div class="text-gray-500 text-sm mb-1">综合达标率</div><div class="text-3xl font-bold text-success">{{ passRate }}%</div><div class="text-xs text-gray-400 mt-1">{{ stats?.passCount ?? 0 }}人达标</div></div>
        <div class="card"><div class="text-gray-500 text-sm mb-1">优秀率</div><div class="text-3xl font-bold">{{ excellentRate }}%</div><div class="text-xs text-gray-400 mt-1">{{ stats?.excellentCount ?? 0 }}人优秀</div></div>
        <div class="card"><div class="text-gray-500 text-sm mb-1">预警总人数</div><div class="text-3xl font-bold text-danger">{{ warnCount }}</div><div class="text-xs text-gray-400 mt-1">重度{{ stats?.heavy ?? 0 }} · 中度{{ stats?.medium ?? 0 }} · 轻度{{ stats?.light ?? 0 }}</div></div>
    </div>
    <div class="grid grid-cols-3 gap-5">
        <div class="card">
            <div class="font-medium text-gray-800 mb-3">部门能力雷达</div>
            <VChart :option="radarOption" height="280px" />
        </div>
        <div class="card">
            <div class="font-medium text-gray-800 mb-3">等级分布</div>
            <VChart :option="pieOption" height="280px" />
        </div>
        <div class="card">
            <div class="font-medium text-gray-800 mb-3">各维度平均得分</div>
            <div class="space-y-3 mt-4">
                <div v-for="d in stats?.avgScores || []" :key="d.dim">
                    <div class="flex justify-between text-sm mb-1"><span>{{ d.dim }}</span><span class="font-medium">{{ d.deptAvg ?? '-' }} 分</span></div>
                    <!-- 平均分进度条加过渡动画，打开页面时平滑增长 -->
                    <div class="h-2 bg-gray-100 rounded-full"><div class="bg-primary h-full rounded-full transition-all duration-700" :style="{ width: (d.deptAvg ?? 0) + '%' }"></div></div>
                </div>
            </div>
        </div>
    </div>
</template>
