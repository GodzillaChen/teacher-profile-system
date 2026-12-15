<script setup>
// @author skye17
// 校级管理端 - 部门对比分析
// 逐个部门调用 GET /api/dept/stats?dept=xxx，取真实人数、综合分、达标/优秀/预警与五维均分
import { computed, ref, watch } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import VChart from '@/components/ui/VChart.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { getDimensions } from '@/api/meta.js'
import { getDeptStats } from '@/api/dept.js'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { pct } from '@/utils/format'
import { CHART_COLORS, tooltip, grid } from '@/utils/chart'

defineOptions({ name: 'AdminCompare' })

const auth = useAuthStore()
const ui = useUiStore()

const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
const rows = ref([])   // 每个部门一行汇总
const loading = ref(false)
let loadedDepts = ''

async function loadDimensions() {
    try {
        const dims = await getDimensions()
        if (Array.isArray(dims) && dims.length) dimensions.value = dims
    } catch (e) {
        // 维度接口失败保留默认维度
    }
}

// 部门字典可能晚于页面挂载就绪，watch 到非空后加载
watch(() => auth.deptList.join('|'), key => {
    if (key) load()
}, { immediate: true })

async function load() {
    const list = [...auth.deptList]
    const key = list.join('|')
    if (!list.length || key === loadedDepts) return
    loadedDepts = key
    loading.value = true
    await loadDimensions()
    try {
        const results = await Promise.all(list.map(d => getDeptStats(d).catch(() => null)))
        rows.value = list.map((d, i) => {
            const s = results[i]
            if (!s) return { d, n: 0, s: '-', r: '-', g: '-', w: '-', dims: [] }
            const n = Number(s.teacherCount) || 0
            const totals = (s.teachers || []).map(t => Number(t.total) || 0)
            const avg = n ? totals.reduce((a, b) => a + b, 0) / n : 0
            const warn = (Number(s.heavy) || 0) + (Number(s.medium) || 0) + (Number(s.light) || 0)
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
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}

// 分组柱状图：每个部门 5 根柱子对应 5 个维度，取该部门各维度真实均分
const compareOption = computed(() => {
    if (!rows.value.length) return { series: [] }
    return {
        tooltip: { ...tooltip, trigger: 'axis', axisPointer: { type: 'shadow' } },
        legend: {
            data: dimensions.value,
            bottom: 0,
            icon: 'circle',
            itemWidth: 8,
            itemHeight: 8,
            textStyle: { color: '#6e7b87', fontSize: 11 }
        },
        grid: grid(44, 20, 24, 56),
        xAxis: {
            type: 'category',
            data: rows.value.map(r => r.d),
            axisLabel: { color: '#35485c', fontSize: 11, interval: 0 },
            axisLine: { lineStyle: { color: '#ded7c8' } },
            axisTick: { show: false }
        },
        yAxis: {
            type: 'value',
            max: 100,
            axisLabel: { color: '#6e7b87', fontSize: 11 },
            splitLine: { lineStyle: { color: '#ebe6da' } }
        },
        series: dimensions.value.map((dim, i) => ({
            name: dim,
            type: 'bar',
            barMaxWidth: 18,
            data: rows.value.map(r => {
                const row = (r.dims || []).find(x => x.dim === dim)
                return row ? Number(row.deptAvg) : 0
            }),
            itemStyle: { color: CHART_COLORS[i % CHART_COLORS.length] }
        }))
    }
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="部门对比分析"
      sub="跨部门多维度对比，数据来自各部门实时评分统计"
    >
      <template #actions>
        <span class="hint">对比部门 {{ rows.length }} 个</span>
      </template>
    </PageHeader>

    <div class="sec-head">
      <span class="sec-no">01</span>
      <span class="sec-head__text">五维得分对比</span>
    </div>
    <div class="card mb-5">
      <LoadingBlock
        v-if="loading"
        :rows="6"
        height="18px"
      />
      <div
        v-else
        class="card__body"
      >
        <VChart
          :option="compareOption"
          height="350px"
        />
      </div>
    </div>

    <div class="sec-head">
      <span class="sec-no">02</span>
      <span class="sec-head__text">核心指标对比表</span>
    </div>
    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="5"
      />
      <EmptyState
        v-else-if="!rows.length"
        title="暂无可对比的部门"
        hint="部门字典为空或统计接口未返回数据"
      />
      <div
        v-else
        class="table-wrap"
      >
        <table class="data-table">
          <thead>
            <tr>
              <th>部门</th>
              <th style="text-align: right">
                人数
              </th>
              <th style="text-align: right">
                综合得分
              </th>
              <th style="text-align: right">
                达标率
              </th>
              <th style="text-align: right">
                优秀率
              </th>
              <th style="text-align: right">
                预警率
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="x in rows"
              :key="x.d"
            >
              <td class="is-strong">
                {{ x.d }}
              </td>
              <td class="is-num mono">
                {{ x.n }}
              </td>
              <td
                class="is-num mono is-strong"
                style="color: var(--navy)"
              >
                {{ x.s }}
              </td>
              <td class="is-num mono">
                {{ x.r }}
              </td>
              <td class="is-num mono">
                {{ x.g }}
              </td>
              <td
                class="is-num mono"
                style="color: var(--danger)"
              >
                {{ x.w }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>
