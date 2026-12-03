<script setup>
// @author skye17
// 校级管理端 - 部门对比分析
// 数据来源：逐个部门调用 GET /api/dept/stats?dept=xxx，取真实人数、综合分、达标/优秀/预警与五维均分
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { store } from '../store.js'
import { getDimensions } from '../api/meta.js'
import { getDeptStats } from '../api/dept.js'

const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
const rows = ref([])          // 每个部门一行汇总
const loading = ref(false)
const loadError = ref('')
let loadedDepts = ''

onMounted(async () => {
    try { dimensions.value = await getDimensions() } catch (e) { /* 保留默认维度 */ }
})

// 部门字典可能晚于页面挂载就绪，watch 到非空后加载一次
watch(() => store.deptList.length, n => {
    if (n) load()
}, { immediate: true })

async function load() {
    const list = [...store.deptList]
    const key = list.join('|')
    if (!list.length || key === loadedDepts) return
    loadedDepts = key
    loading.value = true
    loadError.value = ''
    try {
        const results = await Promise.all(list.map(d => getDeptStats(d).catch(() => null)))
        rows.value = list.map((d, i) => {
            const s = results[i]
            if (!s) return { d, n: 0, s: '-', r: '-', g: '-', w: '-', dims: [] }
            const n = Number(s.teacherCount) || 0
            const totals = (s.teachers || []).map(t => Number(t.total) || 0)
            const avg = n ? totals.reduce((a, b) => a + b, 0) / n : 0
            const warn = (s.heavy || 0) + (s.medium || 0) + (s.light || 0)
            return {
                d,
                n,
                s: avg.toFixed(1),
                r: pct(s.passCount, n),
                g: pct(s.excellentCount, n),
                w: pct(warn, n),
                dims: s.avgScores || []
            }
        })
    } catch (e) {
        loadError.value = e.message
    } finally {
        loading.value = false
    }
}

function pct(part, total) {
    if (!total) return '0.0%'
    return ((Number(part) || 0) / total * 100).toFixed(1) + '%'
}

// 分组柱状图：每个部门 5 根柱子对应 5 个维度，取该部门各维度真实均分
const compareOption = computed(() => ({
    tooltip: { trigger: 'axis' },
    legend: { data: dimensions.value, bottom: 0 },
    grid: { left: 40, right: 20, top: 20, bottom: 50 },
    xAxis: { type: 'category', data: rows.value.map(r => r.d) },
    yAxis: { type: 'value', max: 100 },
    series: dimensions.value.map((dim, i) => ({
        name: dim,
        type: 'bar',
        data: rows.value.map(r => {
            const row = r.dims.find(x => x.dim === dim)
            return row ? Number(row.deptAvg) : 0
        }),
        itemStyle: { color: ['#003366', '#FFB800', '#00B42A', '#FF7A45', '#8854D0'][i] }
    }))
}))
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">部门对比分析</h2>
        <p class="text-gray-500 text-sm mt-1">跨部门多维度对比（数据来自各部门实时评分统计）</p>
        <p v-if="loadError" class="text-danger text-sm mt-1">{{ loadError }}</p>
    </div>
    <div class="card mb-5">
        <VChart :option="compareOption" height="350px" />
    </div>
    <div class="card">
        <div class="font-medium text-gray-800 mb-3">核心指标对比表</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">部门</th>
                    <th class="table-th">人数</th>
                    <th class="table-th">综合得分</th>
                    <th class="table-th">达标率</th>
                    <th class="table-th">优秀率</th>
                    <th class="table-th">预警率</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="rows.length === 0">
                    <td colspan="6" class="table-td text-center text-gray-400 py-8">{{ loading ? '加载中...' : '暂无数据' }}</td>
                </tr>
                <tr v-for="(x, idx) in rows" :key="x.d" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-medium">{{ x.d }}</td>
                    <td class="table-td">{{ x.n }}</td>
                    <td class="table-td text-primary font-medium">{{ x.s }}</td>
                    <td class="table-td">{{ x.r }}</td>
                    <td class="table-td">{{ x.g }}</td>
                    <td class="table-td text-danger">{{ x.w }}</td>
                </tr>
            </tbody>
        </table>
    </div>
</template>
