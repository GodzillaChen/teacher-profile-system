<script setup>
// @author skye17
// 部门管理端 - 维度短板分析
// 数据源：GET /api/dept/stats?dept=本部门 的 avgScores（本部门 vs 全校五维平均）
// 短板诊断按数据自动生成：最低维度为核心短板、次低为次要短板、最高为优势
defineOptions({ name: 'DeptAnalysis' })

import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import VChart from '@/components/ui/VChart.vue'
import { getDeptStats } from '@/api/dept'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { CHART_COLORS, categoryAxis, grid, tooltip, valueAxis } from '@/utils/chart'

const auth = useAuthStore()
const ui = useUiStore()

const stats = ref(null)
const loading = ref(false)

const deptName = computed(() => auth.user?.dept || '')
const dims = computed(() => stats.value?.avgScores || [])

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

// 分组柱状图：深蓝=本部门，黄铜=全校平均；无数据时返回空 series 避免图表报错
const barOption = computed(() => {
    if (!dims.value.length) return { series: [] }
    return {
        tooltip: { ...tooltip, trigger: 'axis', axisPointer: { type: 'shadow' } },
        legend: {
            data: ['本部门', '全校平均'],
            bottom: 0,
            icon: 'rect',
            itemWidth: 10,
            itemHeight: 8,
            textStyle: { fontSize: 11, color: '#6e7b87' }
        },
        grid: grid(44, 16, 24, 44),
        xAxis: categoryAxis(dims.value.map(d => d.dim)),
        yAxis: valueAxis({ max: 100 }),
        series: [
            {
                name: '本部门',
                type: 'bar',
                barWidth: 18,
                itemStyle: { color: CHART_COLORS[0], borderRadius: [2, 2, 0, 0] },
                data: dims.value.map(d => d.deptAvg ?? 0)
            },
            {
                name: '全校平均',
                type: 'bar',
                barWidth: 18,
                itemStyle: { color: CHART_COLORS[1], borderRadius: [2, 2, 0, 0] },
                data: dims.value.map(d => d.schoolAvg ?? 0)
            }
        ]
    }
})

// 短板诊断：按本部门平均分排序生成三档结论（文案口径与旧版一致）
const diagnosis = computed(() => {
    const sorted = [...dims.value].filter(d => d.deptAvg != null).sort((a, b) => a.deptAvg - b.deptAvg)
    if (!sorted.length) return []
    const weakest = sorted[0]
    const second = sorted.length > 1 ? sorted[1] : null
    const strongest = sorted[sorted.length - 1]
    const gap = weakest.schoolAvg != null ? Math.round((weakest.deptAvg - weakest.schoolAvg) * 10) / 10 : 0
    return [
        {
            kind: 'danger',
            title: `核心短板：${weakest.dim}`,
            text: `本部门平均 ${weakest.deptAvg} 分，${gap >= 0 ? '高于' : '低于'}全校平均 ${Math.abs(gap)} 分，建议优先安排专项提升。`
        },
        ...(second && second.dim !== weakest.dim
            ? [{
                kind: 'warn',
                title: `次要短板：${second.dim}`,
                text: `本部门平均 ${second.deptAvg} 分，仍有提升空间，可结合教研活动重点突破。`
            }]
            : []),
        {
            kind: 'ok',
            title: `优势：${strongest.dim}`,
            text: `本部门平均 ${strongest.deptAvg} 分，处于较好水平，可总结推广经验。`
        }
    ]
})

function noteClass(kind) {
    if (kind === 'danger') return 'note note--danger'
    if (kind === 'ok') return 'note note--ok'
    return 'note'
}
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="维度短板分析"
      :sub="`${deptName} · 部门共性短板诊断（基于本部门真实评分与全校平均对比）`"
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

    <div
      v-else
      class="grid-2"
    >
      <div class="card">
        <div class="card__head">
          <div class="card__title">
            各维度得分对比
          </div>
          <span class="card__hint">本部门 vs 全校平均</span>
        </div>
        <div class="card__body">
          <EmptyState
            v-if="!dims.length"
            title="暂无评分数据"
            hint="评分录入后自动生成维度对比"
          />
          <VChart
            v-else
            :option="barOption"
            height="320px"
          />
        </div>
      </div>

      <div class="card">
        <div class="card__head">
          <div class="card__title">
            短板诊断
          </div>
          <span class="card__hint">按平均分自动排序</span>
        </div>
        <div class="card__body">
          <EmptyState
            v-if="!diagnosis.length"
            title="暂无可诊断数据"
            hint="需要至少一个维度的评分"
          />
          <div
            v-else
            class="flex flex-col"
            style="gap: 12px"
          >
            <div
              v-for="item in diagnosis"
              :key="item.title"
              :class="noteClass(item.kind)"
            >
              <div>
                <div class="note__title">
                  {{ item.title }}
                </div>
                <p style="margin-top: 2px">
                  {{ item.text }}
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
