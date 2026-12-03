<script setup>
// @author skye17
// 校级 - 成长分析（横向对比）：按入职年份分组，比较各年份教师最新一期的综合/各维度平均分
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref } from 'vue'
import { getEmployYearGrowth } from '../api/growth.js'

const loading = ref(false)
const data = ref(null) // EmployYearGrowthDTO { years, counts, avgTotal, dims }

async function load() {
    loading.value = true
    try {
        data.value = await getEmployYearGrowth()
    } catch (e) {
        alert(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)

const hasData = computed(() => data.value && data.value.years && data.value.years.length > 0)

// 综合平均分柱状图：x=入职年份，y=综合平均分
const totalBarOption = computed(() => {
    const d = data.value
    if (!d || !d.years || !d.years.length) return {}
    return {
        tooltip: { trigger: 'axis' },
        grid: { left: 40, right: 20, top: 30, bottom: 30 },
        xAxis: { type: 'category', data: d.years.map(y => y + '年') },
        yAxis: { type: 'value', max: 100, min: 50 },
        series: [{
            name: '综合平均分', type: 'bar', data: d.avgTotal, barWidth: 40,
            itemStyle: { color: '#003366' },
            label: { show: true, position: 'top', color: '#003366', fontWeight: 'bold' }
        }]
    }
})

// 各维度分组柱状图：x=入职年份，series=各维度
const dimBarOption = computed(() => {
    const d = data.value
    if (!d || !d.years || !d.years.length || !d.dims || !d.dims.length) return {}
    return {
        tooltip: { trigger: 'axis' },
        legend: { data: d.dims.map(x => x.dim), bottom: 0 },
        grid: { left: 40, right: 20, top: 20, bottom: 40 },
        xAxis: { type: 'category', data: d.years.map(y => y + '年') },
        yAxis: { type: 'value', max: 100, min: 50 },
        series: d.dims.map(x => ({ name: x.dim, type: 'bar', data: x.values }))
    }
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">成长分析（按入职年份）</h2>
        <p class="text-gray-500 text-sm mt-1">横向对比不同入职年份教师的综合能力与各维度平均水平</p>
    </div>

    <div v-if="loading" class="card text-center text-gray-400 py-10">加载中...</div>
    <div v-else-if="!hasData" class="card text-center text-gray-400 py-10">暂无数据</div>

    <template v-else>
        <div class="grid grid-cols-2 gap-5 mb-5">
            <div class="card">
                <div class="font-medium text-gray-800 mb-3">各入职年份综合平均分</div>
                <VChart :option="totalBarOption" height="300px" />
            </div>
            <div class="card">
                <div class="font-medium text-gray-800 mb-3">各维度按入职年份对比</div>
                <VChart :option="dimBarOption" height="300px" />
            </div>
        </div>

        <div class="card">
            <div class="font-medium text-gray-800 mb-3">对比明细</div>
            <table class="w-full">
                <thead>
                    <tr>
                        <th class="table-th">入职年份</th>
                        <th class="table-th">教师数</th>
                        <th class="table-th">综合平均分</th>
                    </tr>
                </thead>
                <tbody>
                    <tr v-if="!hasData">
                        <td colspan="3" class="table-td text-center text-gray-400 py-8">暂无数据</td>
                    </tr>
                    <tr v-for="(y, idx) in data.years" :key="y" class="table-row animate-row"
                        :style="{ animationDelay: (idx * 40) + 'ms' }">
                        <td class="table-td font-medium">{{ y }} 年</td>
                        <td class="table-td text-gray-500">{{ data.counts[idx] }} 人</td>
                        <td class="table-td">
                            <span class="tag bg-primary/10 text-primary">{{ data.avgTotal[idx] ?? '-' }} 分</span>
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
    </template>
</template>
