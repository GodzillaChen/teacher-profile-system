<script setup>
// @author skye17
// 教师端 - 成长趋势分析
// 本人综合分逐期曲线，对比全校平均与同入职年份平均，并给出各维度环比与成长诊断
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import AppTag from '@/components/ui/AppTag.vue'
import VChart from '@/components/ui/VChart.vue'
import { getEmpGrowth } from '@/api/growth'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { CHART_COLORS, categoryAxis, grid, tooltip, valueAxis } from '@/utils/chart'

defineOptions({ name: 'TeacherGrowth' })

const auth = useAuthStore()
const ui = useUiStore()

const loading = ref(false)
const growth = ref(null) // { periods, myTotal, schoolAvg, sameYearAvg, dims }

const hasData = computed(() => Boolean(growth.value && growth.value.periods && growth.value.periods.length))
const dims = computed(() => (growth.value && growth.value.dims) || [])

const trendOption = computed(() => {
    const g = growth.value
    if (!g || !g.periods || !g.periods.length) return { series: [] }
    return {
        tooltip: { ...tooltip, trigger: 'axis' },
        legend: { data: ['综合得分', '全校平均', '同入职年份平均'], bottom: 0, itemWidth: 14, itemHeight: 8, textStyle: { color: '#6e7b87', fontSize: 11 } },
        grid: grid(44, 24, 24, 48),
        xAxis: categoryAxis(g.periods),
        yAxis: valueAxis({ max: 100, min: 50 }),
        series: [
            {
                name: '综合得分',
                type: 'line',
                data: g.myTotal,
                smooth: true,
                symbolSize: 6,
                lineStyle: { color: CHART_COLORS[0], width: 3 },
                itemStyle: { color: CHART_COLORS[0] },
                areaStyle: { color: 'rgba(0, 51, 102, .08)' }
            },
            {
                name: '全校平均',
                type: 'line',
                data: g.schoolAvg,
                smooth: true,
                symbolSize: 4,
                lineStyle: { color: CHART_COLORS[1], width: 2, type: 'dashed' },
                itemStyle: { color: CHART_COLORS[1] }
            },
            {
                name: '同入职年份平均',
                type: 'line',
                data: g.sameYearAvg,
                smooth: true,
                symbolSize: 4,
                lineStyle: { color: CHART_COLORS[2], width: 2, type: 'dashed' },
                itemStyle: { color: CHART_COLORS[2] }
            }
        ]
    }
})

// 成长诊断：按环比变化分类
const diagnosis = computed(() => {
    const up = dims.value.filter(d => d.change != null && d.change > 0)
    const down = dims.value.filter(d => d.change != null && d.change < 0)
    const flat = dims.value.filter(d => d.change != null && d.change === 0)
    return { up, down, flat }
})

function changeTone(change) {
    if (change > 0) return 'ok'
    if (change < 0) return 'danger'
    return 'muted'
}

async function load() {
    const empNo = auth.empNo
    if (!empNo) return
    loading.value = true
    try {
        growth.value = await getEmpGrowth(empNo)
    } catch (e) {
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="成长趋势分析"
      sub="近四学期能力变化追踪，对比全校及同入职年份教师平均水平"
    />

    <div
      v-if="loading"
      class="card"
    >
      <LoadingBlock :rows="6" />
    </div>

    <div
      v-else-if="!hasData"
      class="card"
    >
      <EmptyState
        title="暂无成长数据"
        hint="完成至少一个评价周期的评分后，这里会呈现纵向趋势。"
      />
    </div>

    <template v-else>
      <section class="card mb-5">
        <div class="card__body">
          <div class="sec-head">
            <span class="sec-no">01</span><span class="sec-head__text">综合得分趋势</span>
          </div>
          <VChart
            :option="trendOption"
            height="320px"
          />
        </div>
      </section>

      <div class="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <section class="card">
          <div class="card__body">
            <div class="sec-head">
              <span class="sec-no">02</span><span class="sec-head__text">各维度成长幅度</span>
            </div>
            <div class="flex flex-col">
              <div
                v-for="(d, i) in dims"
                :key="d.dim"
                class="flex items-center justify-between py-3"
                :style="{ borderBottom: i < dims.length - 1 ? '1px solid var(--rule-soft)' : 'none' }"
              >
                <div>
                  <span>{{ d.dim }}</span>
                  <span class="hint ml-2">最新 <span class="mono">{{ d.latest ?? '-' }}</span> 分</span>
                </div>
                <span
                  v-if="d.change == null"
                  class="muted"
                >—</span>
                <span
                  v-else
                  class="mono"
                  style="font-weight: 600"
                  :class="d.change > 0 ? 'is-ok-text' : d.change < 0 ? 'is-danger-text' : 'muted'"
                >
                  {{ d.change > 0 ? '+' : '' }}{{ d.change }} 分
                </span>
              </div>
            </div>
          </div>
        </section>

        <section class="card">
          <div class="card__body">
            <div class="sec-head">
              <span class="sec-no">03</span><span class="sec-head__text">成长诊断</span>
            </div>
            <div class="flex flex-col gap-3">
              <div
                v-if="diagnosis.up.length"
                class="note note--ok"
              >
                <div>
                  <div class="note__title">
                    上升项
                  </div>
                  <div class="mt-1">
                    <AppTag
                      v-for="d in diagnosis.up"
                      :key="d.dim"
                      type="ok"
                      class="mr-2"
                      :text="`${d.dim} +${d.change} 分`"
                    />
                  </div>
                </div>
              </div>
              <div
                v-if="diagnosis.down.length"
                class="note note--danger"
              >
                <div>
                  <div class="note__title">
                    下滑项
                  </div>
                  <div class="mt-1">
                    <AppTag
                      v-for="d in diagnosis.down"
                      :key="d.dim"
                      type="danger"
                      class="mr-2"
                      :text="`${d.dim} ${d.change} 分`"
                    />
                  </div>
                </div>
              </div>
              <div
                v-if="diagnosis.flat.length"
                class="note"
              >
                <div>
                  <div class="note__title">
                    持平项
                  </div>
                  <div class="mt-1">
                    <AppTag
                      v-for="d in diagnosis.flat"
                      :key="d.dim"
                      type="muted"
                      class="mr-2"
                      :text="d.dim"
                    />
                  </div>
                </div>
              </div>
              <p
                v-if="!diagnosis.up.length && !diagnosis.down.length && !diagnosis.flat.length"
                class="hint"
              >
                暂无环比数据（仅有一期评价记录）。
              </p>
            </div>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>

<style scoped>
/* 环比涨跌的文字色，只引用语义令牌，不写死色值 */
.is-ok-text {
    color: var(--ok);
}

.is-danger-text {
    color: var(--danger);
}
</style>
