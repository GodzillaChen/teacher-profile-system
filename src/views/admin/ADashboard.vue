<script setup>
// @author skye17
// 校级管理端 - 全校师资总看板
// 数据来源：GET /api/dept/stats（不传部门 = 全校聚合），指标全部由真实评分计算
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import VChart from '@/components/ui/VChart.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import { getDimensions } from '@/api/meta.js'
import { getDeptStats } from '@/api/dept.js'
import { useUiStore } from '@/stores/ui'
import { pct } from '@/utils/format'
import { CHART_COLORS, tooltip } from '@/utils/chart'

defineOptions({ name: 'AdminDashboard' })

const ui = useUiStore()

// 五个维度名称：默认值兜底，进入页面后从 /api/dimensions 拉取覆盖
const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
const stats = ref(null)
const loading = ref(false)

async function load() {
    loading.value = true
    try {
        try {
            const dims = await getDimensions()
            if (Array.isArray(dims) && dims.length) dimensions.value = dims
        } catch (e) {
            // 维度接口失败保留默认值，不阻断看板
        }
        stats.value = await getDeptStats()
    } catch (e) {
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)

const teacherCount = computed(() => Number(stats.value?.teacherCount) || 0)
const deptCount = computed(() => new Set((stats.value?.teachers || []).map(t => t.dept)).size)
const passRate = computed(() => pct(stats.value?.passCount, teacherCount.value))
const excellentRate = computed(() => pct(stats.value?.excellentCount, teacherCount.value))
const warnCount = computed(() =>
    (Number(stats.value?.heavy) || 0) + (Number(stats.value?.medium) || 0) + (Number(stats.value?.light) || 0))

// 图表一：全校五维平均能力雷达
const radarOption = computed(() => {
    const dims = dimensions.value || []
    if (!dims.length || !stats.value) return { series: [] }
    const avg = stats.value.avgScores || []
    return {
        tooltip: { ...tooltip, trigger: 'item' },
        radar: {
            indicator: dims.map(d => ({ name: d, max: 100 })),
            radius: '64%',
            center: ['50%', '54%'],
            axisName: { color: '#35485c', fontSize: 11 },
            axisLine: { lineStyle: { color: '#ded7c8' } },
            splitLine: { lineStyle: { color: '#ebe6da' } },
            splitArea: { areaStyle: { color: ['#ffffff', '#fbf9f4'] } }
        },
        series: [{
            type: 'radar',
            symbolSize: 4,
            data: [{
                name: '全校均分',
                value: dims.map(d => {
                    const row = avg.find(s => s.dim === d)
                    return row ? Number(row.schoolAvg ?? row.deptAvg ?? 0) : 0
                }),
                areaStyle: { color: 'rgba(0,51,102,.15)' },
                lineStyle: { color: CHART_COLORS[0], width: 2 },
                itemStyle: { color: CHART_COLORS[0] }
            }]
        }]
    }
})

// 图表二：能力等级占比（优秀 >=85 / 良好 70~85 / 待提升 <70）
const levelOption = computed(() => {
    const total = teacherCount.value
    if (!total) return { series: [] }
    const excellent = Number(stats.value?.excellentCount) || 0
    const pass = Number(stats.value?.passCount) || 0
    const good = Math.max(pass - excellent, 0)
    const weak = Math.max(total - pass, 0)
    return {
        tooltip: { ...tooltip, trigger: 'item' },
        legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, textStyle: { color: '#6e7b87', fontSize: 11 } },
        series: [{
            type: 'pie',
            radius: ['48%', '68%'],
            center: ['50%', '46%'],
            data: [
                { value: excellent, name: '优秀', itemStyle: { color: CHART_COLORS[2] } },
                { value: good, name: '良好', itemStyle: { color: CHART_COLORS[0] } },
                { value: weak, name: '待提升', itemStyle: { color: CHART_COLORS[3] } }
            ],
            label: { formatter: '{b}\n{d}%', color: '#35485c', fontSize: 11 },
            labelLine: { lineStyle: { color: '#ded7c8' } }
        }]
    }
})

// 图表三：各部门综合得分横向条形图（按教师明细求部门均值，降序，第一名在最上方）
const rankOption = computed(() => {
    const groups = {}
    ;(stats.value?.teachers || []).forEach(t => {
        const d = t.dept || '未分配'
        if (!groups[d]) groups[d] = []
        groups[d].push(Number(t.total) || 0)
    })
    const rows = Object.entries(groups)
        .map(([d, list]) => ({ d, avg: list.reduce((a, b) => a + b, 0) / list.length }))
        .sort((a, b) => b.avg - a.avg) // ECharts 类目轴第一个在最下方，降序后第一名在最上方
    if (!rows.length) return { series: [] }
    return {
        grid: { left: 110, right: 56, top: 10, bottom: 20, containLabel: true },
        tooltip: { ...tooltip, trigger: 'axis', axisPointer: { type: 'shadow' } },
        xAxis: { type: 'value', max: 100, axisLabel: { color: '#6e7b87', fontSize: 11 }, splitLine: { lineStyle: { color: '#ebe6da' } } },
        yAxis: {
            type: 'category',
            data: rows.map(r => r.d),
            axisLabel: { color: '#35485c', fontSize: 11 },
            axisLine: { show: false },
            axisTick: { show: false }
        },
        series: [{
            type: 'bar',
            data: rows.map(r => Number(r.avg.toFixed(1))),
            itemStyle: { color: CHART_COLORS[0] },
            barWidth: 18,
            label: { show: true, position: 'right', formatter: '{c} 分', color: '#35485c', fontSize: 11 }
        }]
    }
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="全校师资总看板"
      sub="数据实时汇总自教师评分与教科研、课时等业务数据，全部指标由真实评分计算"
    >
      <template #actions>
        <span class="hint">统计口径：全校</span>
      </template>
    </PageHeader>

    <div
      v-if="loading"
      class="card"
    >
      <LoadingBlock
        :rows="8"
        height="18px"
      />
    </div>

    <template v-else>
      <div class="stat-grid stagger mb-5">
        <StatCard
          label="青年教师总数"
          :value="teacherCount"
          unit="人"
          :meta="`覆盖 ${deptCount} 个部门`"
        />
        <StatCard
          label="综合达标率"
          :value="passRate"
          :meta="`达标 ${stats?.passCount || 0} 人（综合分 ≥ 70）`"
        />
        <StatCard
          label="优秀率"
          :value="excellentRate"
          :meta="`${stats?.excellentCount || 0} 人优秀（综合分 ≥ 85）`"
        />
        <StatCard
          label="预警总人次"
          :value="warnCount"
          unit="人次"
          :meta="`重度 ${stats?.heavy || 0} · 中度 ${stats?.medium || 0} · 轻度 ${stats?.light || 0}`"
        />
      </div>

      <div class="sec-head">
        <span class="sec-no">01</span>
        <span class="sec-head__text">能力分布</span>
      </div>
      <div class="grid grid-cols-1 xl:grid-cols-3 gap-5 mb-5">
        <div class="card xl:col-span-2">
          <div class="card__head">
            <div class="card__title">
              全校能力分布雷达
            </div>
            <span class="card__hint">五维全校均分</span>
          </div>
          <div class="card__body">
            <VChart
              :option="radarOption"
              height="300px"
            />
          </div>
        </div>
        <div class="card">
          <div class="card__head">
            <div class="card__title">
              能力等级占比
            </div>
            <span class="card__hint">优秀 / 良好 / 待提升</span>
          </div>
          <div class="card__body">
            <VChart
              :option="levelOption"
              height="300px"
            />
          </div>
        </div>
      </div>

      <div class="sec-head">
        <span class="sec-no">02</span>
        <span class="sec-head__text">部门排名</span>
      </div>
      <div class="card">
        <div class="card__head">
          <div class="card__title">
            各部门综合得分排名
          </div>
          <span class="card__hint">按部门教师明细求平均，降序排列</span>
        </div>
        <div class="card__body">
          <VChart
            :option="rankOption"
            height="280px"
          />
        </div>
      </div>
    </template>
  </div>
</template>
