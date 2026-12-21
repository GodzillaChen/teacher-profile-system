<script setup>
// @author skye17
// 部门管理端 - 部门师资大盘
// 数据源：GET /api/dept/stats?dept=本部门（后端聚合五维平均、等级分布、预警人数）
// 四个指标块 + 三块图：部门 vs 全校雷达、等级分布环形图、各维度平均得分
defineOptions({ name: 'DeptDashboard' })

import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import AppButton from '@/components/ui/AppButton.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import VChart from '@/components/ui/VChart.vue'
import { getDeptStats } from '@/api/dept'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { dash, pct } from '@/utils/format'
import { CHART_COLORS, tooltip } from '@/utils/chart'

const auth = useAuthStore()
const ui = useUiStore()

const stats = ref(null)
const loading = ref(false)

const deptName = computed(() => auth.user?.dept || '')

async function load() {
    loading.value = true
    try {
        stats.value = await getDeptStats(deptName.value)
    } catch (e) {
        ui.error(e.message)
        stats.value = null
    } finally {
        loading.value = false
    }
}

onMounted(load)

const teacherCount = computed(() => stats.value?.teacherCount || 0)
const passCount = computed(() => stats.value?.passCount || 0)
const excellentCount = computed(() => stats.value?.excellentCount || 0)
const warnCount = computed(() => (stats.value?.heavy || 0) + (stats.value?.medium || 0) + (stats.value?.light || 0))

const dims = computed(() => stats.value?.avgScores || [])

// 雷达图：本部门平均（深蓝实线）vs 全校平均（黄铜虚线）；无数据时返回空 series 避免图表报错
const radarOption = computed(() => {
    if (!dims.value.length) return { series: [] }
    return {
        tooltip: { ...tooltip, trigger: 'item' },
        legend: {
            data: ['本部门平均', '全校平均'],
            bottom: 0,
            icon: 'roundRect',
            itemWidth: 10,
            itemHeight: 8,
            textStyle: { fontSize: 11, color: '#6e7b87' }
        },
        radar: {
            indicator: dims.value.map(d => ({ name: d.dim, max: 100 })),
            radius: '60%',
            center: ['50%', '46%'],
            axisName: { color: '#6e7b87', fontSize: 11 },
            axisLine: { lineStyle: { color: '#ebe6da' } },
            splitLine: { lineStyle: { color: '#ebe6da' } },
            splitArea: { areaStyle: { color: ['rgba(255,255,255,0)', 'rgba(0,51,102,.02)'] } }
        },
        series: [{
            type: 'radar',
            symbolSize: 4,
            data: [
                {
                    value: dims.value.map(d => d.deptAvg ?? 0),
                    name: '本部门平均',
                    lineStyle: { color: CHART_COLORS[0], width: 2 },
                    itemStyle: { color: CHART_COLORS[0] },
                    areaStyle: { color: 'rgba(0,51,102,.15)' }
                },
                {
                    value: dims.value.map(d => d.schoolAvg ?? 0),
                    name: '全校平均',
                    lineStyle: { color: CHART_COLORS[1], width: 2, type: 'dashed' },
                    itemStyle: { color: CHART_COLORS[1] }
                }
            ]
        }]
    }
})

// 环形图：优秀 / 良好 / 待提升 人数占比（等级分布口径与列表页一致）
const pieOption = computed(() => {
    const s = stats.value
    if (!s) return { series: [] }
    const excellent = s.excellentCount || 0
    const good = Math.max(0, (s.passCount || 0) - excellent)
    const improve = Math.max(0, (s.teacherCount || 0) - (s.passCount || 0))
    return {
        tooltip: { ...tooltip, trigger: 'item', formatter: '{b}：{c} 人（{d}%）' },
        legend: {
            bottom: 0,
            icon: 'circle',
            itemWidth: 8,
            itemHeight: 8,
            textStyle: { fontSize: 11, color: '#6e7b87' }
        },
        series: [{
            type: 'pie',
            radius: ['52%', '72%'],
            center: ['50%', '45%'],
            itemStyle: { borderColor: '#ffffff', borderWidth: 2 },
            label: { fontSize: 11, color: '#35485c' },
            labelLine: { length: 8, length2: 8, lineStyle: { color: '#ded7c8' } },
            data: [
                { value: excellent, name: '优秀', itemStyle: { color: '#2c6e54' } },
                { value: good, name: '良好', itemStyle: { color: '#003366' } },
                { value: improve, name: '待提升', itemStyle: { color: '#9e2b2b' } }
            ]
        }]
    }
})

// 进度条宽度与着色：>=85 优秀、>=70 达标、其余提示
function barWidth(value) {
    const v = Math.max(0, Math.min(100, Number(value) || 0))
    return `${v}%`
}

function barClass(value) {
    const v = Number(value)
    if (!Number.isFinite(v)) return ''
    if (v >= 85) return 'is-ok'
    if (v < 70) return 'is-danger'
    return ''
}
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="部门师资大盘"
      :sub="`${deptName} · 2025-2026 学年第二学期 · 统计口径：本部门青年教师五维评分、等级分布与预警判定，占比以全校教师数为分母`"
    >
      <template #actions>
        <AppButton
          variant="outline"
          size="sm"
          :loading="loading"
          @click="load"
        >
          刷新数据
        </AppButton>
      </template>
    </PageHeader>

    <LoadingBlock
      v-if="loading && !stats"
      :rows="6"
    />

    <template v-else>
      <div class="stat-grid stagger">
        <StatCard
          label="教师总数"
          :value="stats?.teacherCount ?? '-'"
          unit="人"
          :meta="`占全校教师 ${pct(teacherCount, stats?.schoolTeacherCount || 0)}`"
        />
        <StatCard
          label="综合达标率"
          :value="pct(passCount, teacherCount)"
          :meta="`${passCount} 人达标`"
        />
        <StatCard
          label="优秀率"
          :value="pct(excellentCount, teacherCount)"
          :meta="`${excellentCount} 人优秀`"
        />
        <StatCard
          label="预警总人数"
          :value="warnCount"
          unit="人"
          :meta="`重度 ${stats?.heavy ?? 0} · 中度 ${stats?.medium ?? 0} · 轻度 ${stats?.light ?? 0}`"
        />
      </div>

      <div
        class="sec-head"
        style="margin-top: var(--gap-5)"
      >
        <span class="sec-no">01</span><span class="sec-head__text">结构画像</span>
      </div>

      <div class="grid-3">
        <div class="card">
          <div class="card__head">
            <div class="card__title">
              部门能力雷达
            </div>
            <span class="card__hint">本部门 vs 全校</span>
          </div>
          <div class="card__body">
            <EmptyState
              v-if="!dims.length"
              title="暂无评分数据"
              hint="教师评分录入后自动生成雷达对比"
            />
            <VChart
              v-else
              :option="radarOption"
              height="300px"
            />
          </div>
        </div>

        <div class="card">
          <div class="card__head">
            <div class="card__title">
              等级分布
            </div>
            <span class="card__hint">优秀 / 良好 / 待提升</span>
          </div>
          <div class="card__body">
            <EmptyState
              v-if="!stats"
              title="暂无等级数据"
            />
            <VChart
              v-else
              :option="pieOption"
              height="300px"
            />
          </div>
        </div>

        <div class="card">
          <div class="card__head">
            <div class="card__title">
              各维度平均得分
            </div>
            <span class="card__hint">本部门</span>
          </div>
          <div class="card__body">
            <EmptyState
              v-if="!dims.length"
              title="暂无维度数据"
            />
            <div
              v-else
              class="flex flex-col"
              style="gap: 16px"
            >
              <div
                v-for="d in dims"
                :key="d.dim"
              >
                <div
                  class="flex items-center justify-between"
                  style="margin-bottom: 6px"
                >
                  <span style="font-size: var(--text-sm); color: var(--ink-2)">{{ d.dim }}</span>
                  <span
                    class="mono"
                    style="font-size: var(--text-sm); font-weight: 600; color: var(--navy)"
                  >
                    {{ dash(d.deptAvg) }}
                  </span>
                </div>
                <div class="progress">
                  <div
                    class="progress__fill"
                    :class="barClass(d.deptAvg)"
                    :style="{ width: barWidth(d.deptAvg) }"
                  ></div>
                </div>
                <div
                  class="hint"
                  style="margin-top: 4px"
                >
                  全校平均 {{ dash(d.schoolAvg) }} 分
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
