<script setup>
// @author skye17
// 教师端 - 详细评价报告
// 数据来源：本人最新一期五维评分（后端按业务数据实时计算）+ 全校统计（排名）+ AI 规则点评
// 不再使用写死的示例分数与名次，保证与画像页/看板看到的数据一致
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { listScores } from '../api/score.js'
import { getTeacherByEmpNo } from '../api/teacher.js'
import { getTeacherRank } from '../api/dept.js'
import { summarizeTeacher } from '../api/ai.js'

const dims = ref([])          // [{ name, score, level, desc }]
const period = ref('')        // 当前评价周期，如 2025-2026-2
const total = ref(0)          // 五维平均分
const level = ref('')         // 综合等级
const rank = ref(null)        // 全校排名
const schoolCount = ref(0)    // 全校教师数
const overview = ref('')      // AI 总评
const strengths = ref([])     // 优势项
const weaknesses = ref([])    // 短板项
const suggestions = ref([])   // 改进建议
const loading = ref(true)
const error = ref('')

const ownEmpNo = computed(() => store.currentUser?.empNo || '')

// 单维度等级：与部门统计的预警口径一致（<60 重度、60~70 中度、其余良好/优秀）
function dimLevel(score) {
    if (score >= 85) return '优秀'
    if (score >= 70) return '良好'
    if (score >= 60) return '中度预警'
    return '重度预警'
}

// 综合等级：与部门统计口径一致（>=85 优秀，>=70 良好，>=60 合格）
function totalLevel(score) {
    if (score >= 85) return '优秀'
    if (score >= 70) return '良好'
    if (score >= 60) return '合格'
    return '待提升'
}

// 维度评语：按分数区间生成客观描述，不编造具体事件与获奖信息
function dimDesc(name, score) {
    if (score >= 85) return `${name}表现突出，处于全校前列，建议继续保持并发挥示范作用。`
    if (score >= 70) return `${name}达到良好水平，仍有提升空间，可结合年度目标持续加强。`
    if (score >= 60) return `${name}处于预警边缘，建议制定专项提升计划，避免继续下滑。`
    return `${name}明显低于预警线，需重点关注并尽快补齐短板。`
}

// 等级含"预警"显示红色标签，否则绿色标签
function levelClass(value) {
    return value.includes('预警') ? 'bg-danger/10 text-danger' : 'bg-success/10 text-success'
}

onMounted(async () => {
    if (!ownEmpNo.value) {
        error.value = '当前账号未关联教师档案，无法生成评价报告'
        loading.value = false
        return
    }
    try {
        const [scoreRows, teacher, rankData] = await Promise.all([
            listScores(ownEmpNo.value),
            getTeacherByEmpNo(ownEmpNo.value),
            getTeacherRank(ownEmpNo.value)
        ])
        period.value = scoreRows[0]?.period || ''
        const list = scoreRows.map(s => ({ name: s.dimName, score: Number(s.score) }))
        dims.value = list.map(d => ({
            ...d,
            level: dimLevel(d.score),
            desc: dimDesc(d.name, d.score)
        }))
        total.value = list.length
            ? Number((list.reduce((sum, d) => sum + d.score, 0) / list.length).toFixed(1))
            : 0
        level.value = totalLevel(total.value)

        // 全校排名：后端只返回本人名次与总人数（不下发全校明细）
        rank.value = rankData?.school?.rank ?? null
        schoolCount.value = rankData?.school?.total ?? 0

        // AI 点评：失败时只展示分数，不影响报告主体
        try {
            const ai = await summarizeTeacher({
                empNo: ownEmpNo.value,
                name: teacher?.name,
                dept: teacher?.dept,
                title: teacher?.title,
                teachYears: teacher?.teachYears,
                dimensions: list
            })
            overview.value = ai?.overview || ''
            strengths.value = ai?.strengths || []
            weaknesses.value = ai?.weaknesses || []
            suggestions.value = ai?.suggestions || []
        } catch (e) {
            // 规则引擎不可用时忽略，页面仍可查看分数
        }
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">详细评价报告</h2>
        <p class="text-gray-500 text-sm mt-1">{{ period ? period + ' 评价周期' : '最新评价周期' }}</p>
    </div>

    <div v-if="loading" class="card text-center text-gray-500 text-sm py-10">加载中...</div>
    <div v-else-if="error" class="card text-center text-danger text-sm py-10">{{ error }}</div>

    <div v-else class="card">
        <div class="border-b border-border-light pb-3 mb-4"><div class="font-medium text-lg text-primary">一、综合评价结论</div></div>
        <div class="text-sm text-gray-700 leading-relaxed mb-4">
            本评价周期内，您的综合得分为<strong class="text-primary">{{ total }}</strong>分，能力等级为
            <strong class="text-primary">{{ level }}</strong><template v-if="rank">，在全校 {{ schoolCount }} 位教师中排名第
            <strong class="text-primary">{{ rank }}</strong> 位</template>。
        </div>
        <div v-if="overview" class="text-sm text-gray-700 leading-relaxed mb-4">{{ overview }}</div>

        <div class="border-b border-border-light pb-3 mb-4 mt-6"><div class="font-medium text-lg text-primary">二、分维度详细评价</div></div>
        <div v-for="dim in dims" :key="dim.name" class="mb-5">
            <div class="flex justify-between items-center mb-2">
                <div class="font-medium text-base">{{ dim.name }}</div>
                <div class="flex items-center gap-2">
                    <span class="text-lg font-bold text-primary">{{ dim.score }}</span>
                    <span class="tag" :class="levelClass(dim.level)">{{ dim.level }}</span>
                </div>
            </div>
            <p class="text-sm text-gray-600 leading-relaxed">{{ dim.desc }}</p>
        </div>

        <template v-if="strengths.length || weaknesses.length">
            <div class="border-b border-border-light pb-3 mb-4 mt-6"><div class="font-medium text-lg text-primary">三、优势与短板</div></div>
            <div class="mb-4 text-sm text-gray-700 leading-relaxed">
                <div v-for="(item, i) in strengths" :key="'s' + i" class="mb-1">优势 {{ i + 1 }}：{{ item }}</div>
                <div v-for="(item, i) in weaknesses" :key="'w' + i" class="mb-1">短板 {{ i + 1 }}：{{ item }}</div>
            </div>
        </template>

        <template v-if="suggestions.length">
            <div class="border-b border-border-light pb-3 mb-4 mt-6"><div class="font-medium text-lg text-primary">四、改进建议</div></div>
            <div class="text-sm text-gray-700 leading-relaxed">
                <div v-for="(item, i) in suggestions" :key="'g' + i" class="mb-1">{{ i + 1 }}. {{ item }}</div>
            </div>
        </template>
    </div>
</template>
