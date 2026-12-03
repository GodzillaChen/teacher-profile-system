<script setup>
// @author skye17
// 教师端 - 个人画像总览（对应原 HTML renderTeacherDashboard + initTeacherCharts）
import VChart from '../components/VChart.vue'
import { computed, onMounted, ref } from 'vue'
import { getDimensions } from '../api/meta.js'
import { listScores } from '../api/score.js'
import { getTeacherRank } from '../api/dept.js'
import { store } from '../store.js'

// 五个维度名称：默认值兜底（后端未启动时页面仍可渲染），进入页面后从 /api/dimensions 拉取覆盖
const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])

// 当前教师五维得分：从 t_score 动态读取（后端已按规则覆盖师德师风：正常 100 / 有师德问题 0）
const scoreRows = ref([])
const loading = ref(false)

async function loadScores() {
    const empNo = store.currentUser?.empNo
    if (!empNo) return
    loading.value = true
    try {
        scoreRows.value = await listScores(empNo)
    } catch (e) {
        /* 拉取失败保持空数据，页面显示待评价 */
    } finally {
        loading.value = false
    }
}

onMounted(async () => {
    loadScores()
    loadRank()
    try { dimensions.value = await getDimensions() } catch (e) { /* 拉取失败保留默认值 */ }
})

// 全校 / 部门排名：后端只返回本人的名次与基数，不再向教师端下发全校明细
const rankInfo = ref(null)
async function loadRank() {
    const empNo = store.currentUser?.empNo
    if (!empNo) return
    try {
        rankInfo.value = await getTeacherRank(empNo)
    } catch (e) {
        /* 排名依赖统计接口，失败时卡片显示 - */
    }
}

// 按维度顺序对齐得分；无记录记 0，页面显示"待评价"
const scores = computed(() => dimensions.value.map(d => {
    const row = scoreRows.value.find(s => s.dimName === d)
    return row ? Number(row.score) : 0
}))

// 是否已有该维度评分记录（区分 0 分与"待评价"）
const hasScore = computed(() => dimensions.value.map(d => scoreRows.value.some(s => s.dimName === d)))

// 综合得分 = 已有评分维度的平均分（四舍五入保留 1 位）
const totalScore = computed(() => {
    const valid = scores.value.filter((s, i) => hasScore.value[i])
    if (!valid.length) return 0
    return Math.round(valid.reduce((a, b) => a + b, 0) / valid.length * 10) / 10
})

// 五维能力雷达图的 ECharts 配置：依赖 dimensions，用 computed 在维度加载后自动重算
const radarOption = computed(() => ({
    radar: {
        indicator: dimensions.value.map(d => ({ name: d, max: 100 })),
        radius: '70%',
        axisName: { color: '#666', fontSize: 12 }
    },
    series: [{
        type: 'radar',
        data: [{
            value: scores.value,
            areaStyle: { color: 'rgba(0,51,102,0.15)' },
            lineStyle: { color: '#003366', width: 2 },
            itemStyle: { color: '#003366' }
        }]
    }]
}))

// 预警项：单维 <60 重度、60~70 中度；无单项预警但综合分 70~75 记轻度
const warnings = computed(() => {
    const list = []
    dimensions.value.forEach((d, i) => {
        if (!hasScore.value[i]) return
        const v = scores.value[i]
        if (v < 60) list.push({ level: '重度', dim: d, cls: 'bg-danger/10 text-danger' })
        else if (v < 70) list.push({ level: '中度', dim: d, cls: 'bg-warning/10 text-warning' })
    })
    if (!list.length && totalScore.value > 0 && totalScore.value < 75) {
        list.push({ level: '轻度', dim: '综合得分', cls: 'bg-accent/10 text-accent' })
    }
    return list
})

// 能力标签云：根据各维度实际得分自动生成，不再使用固定文案
const tags = computed(() => dimensions.value.map((d, i) => {
    if (!hasScore.value[i]) return null
    const v = scores.value[i]
    if (v >= 85) return { text: d + '优秀', cls: 'bg-primary/10 text-primary' }
    if (v >= 70) return { text: d + '良好', cls: 'bg-success/10 text-success' }
    if (v >= 60) return { text: d + '待提升', cls: 'bg-accent/10 text-accent' }
    return { text: d + '短板', cls: 'bg-danger/10 text-danger' }
}).filter(Boolean))

// 根据分数返回进度条颜色：<60 红 / <70 橙 / <75 黄 / 其余绿
function scoreColor(s) {
    if (s < 60) return 'bg-danger'
    if (s < 70) return 'bg-warning'
    if (s < 75) return 'bg-accent'
    return 'bg-success'
}
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">个人数字画像总览</h2>
        <p class="text-gray-500 text-sm mt-1">2025-2026学年 第二学期</p>
    </div>
    <div v-if="warnings.length" class="bg-accent/10 border border-accent/30 rounded-lg p-4 mb-5 flex items-start gap-3">
        <span class="text-accent text-xl">⚠️</span>
        <div>
            <div class="font-medium text-gray-800 mb-1">当前存在 {{ warnings.length }} 项能力预警</div>
            <div class="text-sm text-gray-600">
                <span v-for="w in warnings" :key="w.dim" class="tag mr-2" :class="w.cls">{{ w.level }}预警 {{ w.dim }}</span>
            </div>
        </div>
    </div>
    <div v-else class="bg-success/10 border border-success/30 rounded-lg p-4 mb-5 flex items-center gap-3">
        <span class="text-success text-xl">✅</span>
        <div class="font-medium text-gray-800">当前无能力预警，五维表现稳定</div>
    </div>
    <div class="grid grid-cols-4 gap-4 mb-5">
        <div class="card"><div class="text-gray-500 text-sm mb-1">综合得分</div><div class="text-3xl font-bold text-primary">{{ totalScore }}</div><div class="text-xs text-gray-400 mt-1">五维得分均值</div></div>
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">全校排名</div>
            <div class="text-3xl font-bold">{{ rankInfo?.school?.rank ?? '-' }}<span class="text-base text-gray-400">/{{ rankInfo?.school?.total ?? '-' }}</span></div>
            <div class="text-xs text-gray-400 mt-1">按综合得分排序</div>
        </div>
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">部门排名</div>
            <div class="text-3xl font-bold">{{ rankInfo?.dept?.rank ?? '-' }}<span class="text-base text-gray-400">/{{ rankInfo?.dept?.total ?? '-' }}</span></div>
            <div class="text-xs text-gray-400 mt-1">{{ rankInfo?.dept?.name || '本部门' }}</div>
        </div>
        <div class="card">
            <div class="text-gray-500 text-sm mb-1">预警项数</div>
            <div class="text-3xl font-bold" :class="warnings.length ? 'text-danger' : 'text-success'">{{ warnings.length }}</div>
            <div class="text-xs text-gray-400 mt-1">重度 {{ warnings.filter(w => w.level === '重度').length }} 项 · 中度 {{ warnings.filter(w => w.level === '中度').length }} 项</div>
        </div>
    </div>
    <div class="grid grid-cols-3 gap-5">
        <div class="card col-span-1">
            <div class="font-medium text-gray-800 mb-3">五维能力雷达图</div>
            <VChart :option="radarOption" height="300px" />
        </div>
        <div class="card col-span-2">
            <div class="font-medium text-gray-800 mb-3">能力标签云</div>
            <div class="flex flex-wrap gap-2 mb-4">
                <span v-for="t in tags" :key="t.text" class="tag text-sm px-3 py-1" :class="t.cls">{{ t.text }}</span>
            </div>
            <div class="font-medium text-gray-800 mb-3 mt-5">各维度得分明细</div>
            <div class="space-y-3">
                <div v-for="(dim, idx) in dimensions" :key="dim">
                    <div class="flex justify-between text-sm mb-1">
                        <span>{{ dim }}</span>
                        <span v-if="!hasScore[idx]" class="font-medium text-gray-400">待评价</span>
                        <span v-else class="font-medium">
                            {{ scores[idx] }}
                            <span v-if="dim === '师德师风' && scores[idx] === 0" class="text-xs text-danger ml-1">一票否决</span>
                        </span>
                    </div>
                    <div class="h-2 bg-gray-100 rounded-full overflow-hidden">
                        <!-- 进度条加 transition-all：页面打开时从 0 平滑增长到目标宽度 -->
                        <div class="h-full rounded-full transition-all duration-700" :class="scoreColor(scores[idx])" :style="{ width: scores[idx] + '%' }"></div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>
