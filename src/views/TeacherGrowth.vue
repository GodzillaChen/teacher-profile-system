<script setup>
// @author skye17
// 教师端 - 成长趋势分析（纵向对比 + 全校 / 同入职年份对比）
// 数据来源：后端 /api/growth/emp-no/{empNo}，展示本人综合分逐期曲线，
//           以及各维度相对上一期的环比变化（+为增长 / -为下滑）
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { getEmpGrowth } from '../api/growth.js'

const loading = ref(false)
const growth = ref(null) // EmpGrowthDTO { periods, myTotal, schoolAvg, sameYearAvg, dims }

async function load() {
    const empNo = store.currentUser && store.currentUser.empNo
    if (!empNo) return
    loading.value = true
    try {
        growth.value = await getEmpGrowth(empNo)
    } catch (e) {
        alert(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)

const hasData = computed(() => growth.value && growth.value.periods && growth.value.periods.length > 0)

// 折线图：本人综合分（实线）vs 全校平均（黄虚线）vs 同入职年份平均（绿虚线）
const trendOption = computed(() => {
    const g = growth.value
    if (!g || !g.periods || !g.periods.length) return {}
    return {
        tooltip: { trigger: 'axis' },
        legend: { data: ['综合得分', '全校平均', '同入职年份平均'], bottom: 0 },
        grid: { left: 40, right: 20, top: 20, bottom: 40 },
        xAxis: { type: 'category', data: g.periods },
        yAxis: { type: 'value', max: 100, min: 50 },
        series: [
            { name: '综合得分', type: 'line', data: g.myTotal, smooth: true, lineStyle: { color: '#003366', width: 3 }, areaStyle: { color: 'rgba(0,51,102,0.08)' } },
            { name: '全校平均', type: 'line', data: g.schoolAvg, smooth: true, lineStyle: { color: '#FFB800', width: 2, type: 'dashed' } },
            { name: '同入职年份平均', type: 'line', data: g.sameYearAvg, smooth: true, lineStyle: { color: '#00B050', width: 2, type: 'dashed' } }
        ]
    }
})

const dims = computed(() => (growth.value && growth.value.dims) || [])

// 成长诊断：按环比变化分类
const diagnosis = computed(() => {
    const up = dims.value.filter(d => d.change != null && d.change > 0)
    const down = dims.value.filter(d => d.change != null && d.change < 0)
    const flat = dims.value.filter(d => d.change != null && d.change === 0)
    return { up, down, flat }
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">成长趋势分析</h2>
        <p class="text-gray-500 text-sm mt-1">近四学期能力变化追踪，对比全校及同入职年份教师平均水平</p>
    </div>

    <!-- 无数据占位 -->
    <div v-if="!loading && !hasData" class="card text-center text-gray-400 py-10">暂无成长数据</div>

    <template v-else>
        <div class="card mb-5">
            <div class="font-medium text-gray-800 mb-3">综合得分趋势</div>
            <VChart :option="trendOption" height="300px" />
        </div>
        <div class="grid grid-cols-2 gap-5">
            <div class="card">
                <div class="font-medium text-gray-800 mb-3">各维度成长幅度</div>
                <div class="space-y-3 mt-4">
                    <div v-for="d in dims" :key="d.dim" class="flex justify-between items-center">
                        <div>
                            <span class="text-sm">{{ d.dim }}</span>
                            <span class="text-xs text-gray-400 ml-2">{{ d.latest ?? '-' }} 分</span>
                        </div>
                        <span v-if="d.change == null" class="text-sm text-gray-300">—</span>
                        <span v-else class="text-sm font-medium" :class="d.change > 0 ? 'text-success' : d.change < 0 ? 'text-danger' : 'text-gray-400'">
                            {{ d.change > 0 ? '+' : '' }}{{ d.change }} 分
                        </span>
                    </div>
                </div>
            </div>
            <div class="card">
                <div class="font-medium text-gray-800 mb-3">成长诊断</div>
                <div class="text-sm text-gray-600 space-y-2 mt-2">
                    <p v-if="diagnosis.up.length">
                        📈 <strong class="text-success">上升项：</strong>
                        <span v-for="(d, i) in diagnosis.up" :key="d.dim">{{ d.dim }} +{{ d.change }} 分{{ i < diagnosis.up.length - 1 ? '、' : '' }}</span>。
                    </p>
                    <p v-if="diagnosis.down.length">
                        📉 <strong class="text-danger">下滑项：</strong>
                        <span v-for="(d, i) in diagnosis.down" :key="d.dim">{{ d.dim }} {{ d.change }} 分{{ i < diagnosis.down.length - 1 ? '、' : '' }}</span>，需重点关注。
                    </p>
                    <p v-if="diagnosis.flat.length">
                        ⚖️ <strong class="text-gray-500">持平项：</strong>
                        <span v-for="(d, i) in diagnosis.flat" :key="d.dim">{{ d.dim }}{{ i < diagnosis.flat.length - 1 ? '、' : '' }}</span>。
                    </p>
                    <p v-if="!diagnosis.up.length && !diagnosis.down.length && !diagnosis.flat.length" class="text-gray-400">
                        暂无环比数据（仅有一期评价记录）。
                    </p>
                </div>
            </div>
        </div>
    </template>
</template>
