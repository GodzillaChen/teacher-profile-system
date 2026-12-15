<script setup>
// @author skye17
// 教师端 - 个人画像总览
// 数据来源：五维配置 /api/dimensions、个人评分 /api/scores、全校与部门排名 /api/dept/rank
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import VChart from '@/components/ui/VChart.vue'
import { getDimensions } from '@/api/meta'
import { listScores } from '@/api/score'
import { getTeacherRank } from '@/api/dept'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { CHART_COLORS } from '@/utils/chart'

defineOptions({ name: 'TeacherDashboard' })

const auth = useAuthStore()
const ui = useUiStore()

// 五个维度名称：默认值兜底，进入页面后从接口拉取覆盖
const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
const scoreRows = ref([])
const rankInfo = ref(null)
const loading = ref(true)

const period = computed(() => scoreRows.value[0]?.period || '')
const subText = computed(() => {
    const parts = [auth.user?.dept, period.value].filter(Boolean)
    return parts.length ? parts.join(' · ') : '个人档案、评分与排名的汇总视图'
})

// 按维度顺序对齐得分；无记录记 0，页面显示"待评价"
const scores = computed(() => dimensions.value.map(d => {
    const row = scoreRows.value.find(s => s.dimName === d)
    return row ? Number(row.score) : 0
}))

// 是否已有该维度评分记录（区分 0 分与"待评价"）
const hasScore = computed(() => dimensions.value.map(d => scoreRows.value.some(s => s.dimName === d)))

// 综合得分 = 已有评分维度的平均分（保留 1 位小数）
const totalScore = computed(() => {
    const valid = scores.value.filter((s, i) => hasScore.value[i])
    if (!valid.length) return 0
    return Math.round(valid.reduce((a, b) => a + b, 0) / valid.length * 10) / 10
})

// 五维能力雷达图：没有评分数据时返回空 series，避免 ECharts 空指标报错
const radarOption = computed(() => {
    if (!dimensions.value.length || !hasScore.value.some(Boolean)) return { series: [] }
    return {
        tooltip: {},
        radar: {
            indicator: dimensions.value.map(d => ({ name: d, max: 100 })),
            radius: '68%',
            axisName: { color: '#6e7b87', fontSize: 12 },
            splitLine: { lineStyle: { color: '#ebe6da' } },
            splitArea: { areaStyle: { color: ['#fbf9f4', '#ffffff'] } },
            axisLine: { lineStyle: { color: '#ded7c8' } }
        },
        series: [{
            type: 'radar',
            data: [{
                value: scores.value,
                areaStyle: { color: 'rgba(0, 51, 102, .15)' },
                lineStyle: { color: CHART_COLORS[0], width: 2 },
                itemStyle: { color: CHART_COLORS[0] }
            }]
        }]
    }
})

// 预警项：单维 <60 重度、60~70 中度；无单项预警但综合分 70~75 记轻度
const warnings = computed(() => {
    const list = []
    dimensions.value.forEach((d, i) => {
        if (!hasScore.value[i]) return
        const v = scores.value[i]
        if (v < 60) list.push({ level: '重度', dim: d, type: 'danger' })
        else if (v < 70) list.push({ level: '中度', dim: d, type: 'warn' })
    })
    if (!list.length && totalScore.value > 0 && totalScore.value < 75) {
        list.push({ level: '轻度', dim: '综合得分', type: 'navy' })
    }
    return list
})

// 能力标签：按各维度实际得分生成
const tags = computed(() => dimensions.value.map((d, i) => {
    if (!hasScore.value[i]) return null
    const v = scores.value[i]
    if (v >= 85) return { text: d + '优秀', type: 'ok' }
    if (v >= 70) return { text: d + '良好', type: 'navy' }
    if (v >= 60) return { text: d + '待提升', type: 'warn' }
    return { text: d + '短板', type: 'danger' }
}).filter(Boolean))

// 进度条档位：<60 危险 / <70 预警 / <75 黄铜 / 其余达标
function scoreTone(s) {
    if (s < 60) return 'is-danger'
    if (s < 70) return 'is-warn'
    if (s < 75) return 'is-brass'
    return 'is-ok'
}

async function loadScores() {
    const empNo = auth.empNo
    if (!empNo) {
        loading.value = false
        return
    }
    try {
        scoreRows.value = await listScores(empNo)
    } catch (e) {
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}

async function loadRank() {
    const empNo = auth.empNo
    if (!empNo) return
    try {
        rankInfo.value = await getTeacherRank(empNo)
    } catch (e) {
        ui.error(e.message)
    }
}

onMounted(async () => {
    loadScores()
    loadRank()
    try {
        dimensions.value = await getDimensions()
    } catch (e) {
        // 接口不可用时保留默认维度，页面仍可渲染
    }
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="个人画像总览"
      :sub="subText"
    />

    <div
      v-if="loading"
      class="card"
    >
      <LoadingBlock :rows="6" />
    </div>

    <template v-else>
      <!-- 预警提示：文字与细线表达，常态时转为达标说明 -->
      <div
        v-if="warnings.length"
        class="note mb-5"
        :class="warnings.some(w => w.level !== '轻度') ? 'note--danger' : ''"
      >
        <div>
          <div class="note__title">
            当前存在 {{ warnings.length }} 项能力预警
          </div>
          <div class="flex flex-wrap items-center gap-2 mt-2">
            <AppTag
              v-for="w in warnings"
              :key="w.dim"
              :type="w.type"
              :text="`${w.level}预警 · ${w.dim}`"
            />
          </div>
        </div>
      </div>
      <div
        v-else
        class="note note--ok mb-5"
      >
        <div>
          <div class="note__title">
            当前无能力预警
          </div>
          <div class="muted mt-1">
            五维得分均在预警线以上，请保持现有节奏。
          </div>
        </div>
      </div>

      <div class="stat-grid">
        <StatCard
          label="综合得分"
          :value="totalScore"
          unit="分"
          meta="五维得分均值"
        />
        <StatCard
          label="全校排名"
          :value="rankInfo?.school?.rank ?? '-'"
          :meta="`共 ${rankInfo?.school?.total ?? '-'} 人 · 按综合得分排序`"
        />
        <StatCard
          label="部门排名"
          :value="rankInfo?.dept?.rank ?? '-'"
          :meta="`${rankInfo?.dept?.name || '本部门'} · 共 ${rankInfo?.dept?.total ?? '-'} 人`"
        />
        <StatCard
          label="预警项数"
          :value="warnings.length"
          :meta="`重度 ${warnings.filter(w => w.level === '重度').length} 项 · 中度 ${warnings.filter(w => w.level === '中度').length} 项`"
        />
      </div>

      <div class="grid grid-cols-1 xl:grid-cols-3 gap-5 mt-5">
        <section class="card">
          <div class="card__body">
            <div class="sec-head">
              <span class="sec-no">01</span><span class="sec-head__text">五维能力雷达</span>
            </div>
            <VChart
              :option="radarOption"
              height="300px"
            />
            <p class="hint mt-3">
              各维度满分 100 分，由培训学时、教科研成果、计划任务与学历职称等数据自动计算。
            </p>
          </div>
        </section>

        <section class="card xl:col-span-2">
          <div class="card__body">
            <div class="sec-head">
              <span class="sec-no">02</span><span class="sec-head__text">能力标签与维度明细</span>
            </div>

            <div class="flex flex-wrap gap-2 mb-5">
              <AppTag
                v-for="t in tags"
                :key="t.text"
                :type="t.type"
                :text="t.text"
              />
              <span
                v-if="!tags.length"
                class="hint"
              >暂无评分记录，标签将在评分生成后自动出现。</span>
            </div>

            <div class="flex flex-col gap-4">
              <div
                v-for="(dim, idx) in dimensions"
                :key="dim"
              >
                <div class="flex items-baseline justify-between mb-1.5">
                  <span>{{ dim }}</span>
                  <span
                    v-if="!hasScore[idx]"
                    class="hint"
                  >待评价</span>
                  <span
                    v-else
                    class="mono"
                    style="color: var(--navy); font-weight: 600"
                  >
                    {{ scores[idx] }}
                    <small style="color: var(--ink-4); font-weight: 400">分</small>
                    <span
                      v-if="dim === '师德师风' && scores[idx] === 0"
                      class="tag tag--danger ml-2"
                    >一票否决</span>
                  </span>
                </div>
                <div class="progress">
                  <div
                    class="progress__fill"
                    :class="scoreTone(scores[idx])"
                    :style="{ width: (hasScore[idx] ? scores[idx] : 0) + '%' }"
                  ></div>
                </div>
              </div>
            </div>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>
