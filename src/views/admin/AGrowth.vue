<script setup>
// @author skye17
// 校级 - 成长分析（横向对比）：按入职年份分组，比较各年份教师最新一期的综合 / 各维度平均分
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import VChart from '@/components/ui/VChart.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { getEmployYearGrowth } from '@/api/growth.js'
import { useUiStore } from '@/stores/ui'
import { CHART_COLORS, tooltip, grid } from '@/utils/chart'

defineOptions({ name: 'AdminGrowth' })

const ui = useUiStore()

const loading = ref(false)
const data = ref(null) // { years, counts, avgTotal, dims }

async function load() {
    loading.value = true
    try {
        data.value = await getEmployYearGrowth()
    } catch (e) {
        ui.error(e.message)
        data.value = null
    } finally {
        loading.value = false
    }
}
onMounted(load)

const hasData = computed(() => Boolean(data.value && data.value.years && data.value.years.length))
const yearLabels = computed(() => (data.value?.years || []).map(y => `${y}年`))

// 综合平均分柱状图：x=入职年份，y=综合平均分
const totalBarOption = computed(() => {
    if (!hasData.value) return { series: [] }
    return {
        tooltip: { ...tooltip, trigger: 'axis', axisPointer: { type: 'shadow' } },
        grid: grid(44, 24, 28, 28),
        xAxis: {
            type: 'category',
            data: yearLabels.value,
            axisLabel: { color: '#35485c', fontSize: 11 },
            axisLine: { lineStyle: { color: '#ded7c8' } },
            axisTick: { show: false }
        },
        yAxis: {
            type: 'value',
            max: 100,
            axisLabel: { color: '#6e7b87', fontSize: 11 },
            splitLine: { lineStyle: { color: '#ebe6da' } }
        },
        series: [{
            name: '综合平均分',
            type: 'bar',
            data: data.value.avgTotal,
            barMaxWidth: 40,
            itemStyle: { color: CHART_COLORS[0] },
            label: { show: true, position: 'top', color: '#003366', fontSize: 11 }
        }]
    }
})

// 各维度分组柱状图：x=入职年份，series=各维度
const dimBarOption = computed(() => {
    const d = data.value
    if (!hasData.value || !d.dims || !d.dims.length) return { series: [] }
    return {
        tooltip: { ...tooltip, trigger: 'axis', axisPointer: { type: 'shadow' } },
        legend: {
            data: d.dims.map(x => x.dim),
            bottom: 0,
            icon: 'circle',
            itemWidth: 8,
            itemHeight: 8,
            textStyle: { color: '#6e7b87', fontSize: 11 }
        },
        grid: grid(44, 20, 24, 56),
        xAxis: {
            type: 'category',
            data: yearLabels.value,
            axisLabel: { color: '#35485c', fontSize: 11 },
            axisLine: { lineStyle: { color: '#ded7c8' } },
            axisTick: { show: false }
        },
        yAxis: {
            type: 'value',
            max: 100,
            axisLabel: { color: '#6e7b87', fontSize: 11 },
            splitLine: { lineStyle: { color: '#ebe6da' } }
        },
        series: d.dims.map((x, i) => ({
            name: x.dim,
            type: 'bar',
            barMaxWidth: 18,
            data: x.values || [],
            itemStyle: { color: CHART_COLORS[i % CHART_COLORS.length] }
        }))
    }
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="成长分析"
      sub="横向对比不同入职年份教师的综合能力与各维度平均水平"
    >
      <template #actions>
        <span class="hint">分组口径：入职年份</span>
      </template>
    </PageHeader>

    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="8"
        height="18px"
      />
      <EmptyState
        v-else-if="!hasData"
        title="暂无成长对比数据"
        hint="教师评分数据积累后，这里会按入职年份汇总"
      />

      <template v-else>
        <div
          class="sec-head"
          style="margin: 20px 20px 14px"
        >
          <span class="sec-no">01</span>
          <span class="sec-head__text">年份对比图表</span>
        </div>
        <div class="grid grid-cols-1 xl:grid-cols-2 gap-5 px-5 mb-5">
          <div>
            <div class="card__hint mb-2">
              各入职年份综合平均分
            </div>
            <VChart
              :option="totalBarOption"
              height="300px"
            />
          </div>
          <div>
            <div class="card__hint mb-2">
              各维度按入职年份对比
            </div>
            <VChart
              :option="dimBarOption"
              height="300px"
            />
          </div>
        </div>

        <div
          class="sec-head"
          style="margin: 0 20px 14px"
        >
          <span class="sec-no">02</span>
          <span class="sec-head__text">对比明细</span>
        </div>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>入职年份</th>
                <th style="text-align: right">
                  教师数
                </th>
                <th style="text-align: right">
                  综合平均分
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(y, idx) in data.years"
                :key="y"
              >
                <td class="is-strong mono">
                  {{ y }} 年
                </td>
                <td class="is-num mono">
                  {{ data.counts[idx] }} 人
                </td>
                <td
                  class="is-num mono is-strong"
                  style="color: var(--navy)"
                >
                  {{ data.avgTotal[idx] ?? '—' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div style="height: 20px"></div>
      </template>
    </div>
  </div>
</template>
