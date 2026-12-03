<script setup>
// @author skye17
// 部门管理端 - 维度短板分析（真实数据版）
// 数据源：GET /api/dept/stats?dept=本部门 的 avgScores（本部门 vs 全校五维平均）
// 短板诊断按数据自动生成：平均分最低的维度为核心短板、次低为次要短板、最高为优势
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { getDeptStats } from '../api/dept.js'

const stats = ref(null)
const error = ref('')

const myDept = () => store.currentUser?.dept || ''

onMounted(async () => {
    try {
        stats.value = await getDeptStats(myDept())
    } catch (e) {
        error.value = e.message
    }
})

const dims = computed(() => stats.value?.avgScores || [])

// 柱状图：各维度「本部门 vs 全校平均」真实得分对比；数据未加载时返回空 series 避免图表报错
const barOption = computed(() => {
    if (!dims.value.length) return { series: [] }
    return {
        tooltip: { trigger: 'axis' },
        legend: { data: ['本部门', '全校平均'], bottom: 0 },
        grid: { left: 40, right: 20, top: 20, bottom: 40 },
        xAxis: { type: 'category', data: dims.value.map(d => d.dim) },
        yAxis: { type: 'value', max: 100 },
        series: [
            { name: '本部门', type: 'bar', data: dims.value.map(d => d.deptAvg ?? 0), itemStyle: { color: '#003366' }, barWidth: 20 },
            { name: '全校平均', type: 'bar', data: dims.value.map(d => d.schoolAvg ?? 0), itemStyle: { color: '#FFB800' }, barWidth: 20 }
        ]
    }
})

// 短板诊断：按本部门平均分排序生成三档结论
const diagnosis = computed(() => {
    const sorted = [...dims.value].filter(d => d.deptAvg != null).sort((a, b) => a.deptAvg - b.deptAvg)
    if (sorted.length === 0) return []
    const weakest = sorted[0]
    const second = sorted.length > 1 ? sorted[1] : null
    const strongest = sorted[sorted.length - 1]
    const gap = weakest.schoolAvg != null ? Math.round((weakest.deptAvg - weakest.schoolAvg) * 10) / 10 : 0
    return [
        {
            cls: 'bg-danger/5 border-danger', textCls: 'text-danger',
            title: `核心短板：${weakest.dim}`,
            text: `本部门平均 ${weakest.deptAvg} 分，${gap >= 0 ? '高于' : '低于'}全校平均 ${Math.abs(gap)} 分，建议优先安排专项提升。`
        },
        ...(second && second.dim !== weakest.dim ? [{
            cls: 'bg-warning/5 border-warning', textCls: 'text-warning',
            title: `次要短板：${second.dim}`,
            text: `本部门平均 ${second.deptAvg} 分，仍有提升空间，可结合教研活动重点突破。`
        }] : []),
        {
            cls: 'bg-success/5 border-success', textCls: 'text-success',
            title: `优势：${strongest.dim}`,
            text: `本部门平均 ${strongest.deptAvg} 分，处于较好水平，可总结推广经验。`
        }
    ]
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">维度短板分析</h2>
        <p class="text-gray-500 text-sm mt-1">{{ myDept() }} · 部门共性短板（基于本部门真实评分）</p>
    </div>

    <div v-if="error" class="card text-sm text-red-600 mb-4">{{ error }}</div>

    <div class="grid grid-cols-2 gap-5">
        <div class="card">
            <div class="font-medium text-gray-800 mb-3">各维度得分对比</div>
            <VChart :option="barOption" height="300px" />
        </div>
        <div class="card">
            <div class="font-medium text-gray-800 mb-3">短板诊断</div>
            <div class="space-y-3 mt-2 text-sm text-gray-600">
                <div v-for="(d, i) in diagnosis" :key="i" class="p-3 rounded border-l-2" :class="d.cls">
                    <div class="font-medium mb-1" :class="d.textCls">{{ d.title }}</div>
                    <p>{{ d.text }}</p>
                </div>
            </div>
        </div>
    </div>
</template>
