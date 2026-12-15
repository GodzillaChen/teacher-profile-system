<script setup>
// @author skye17
// 课时汇总页签：统计卡 + 月度柱状图 + 月度明细 + Excel 导入
import { computed } from 'vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatCard from '@/components/ui/StatCard.vue'
import VChart from '@/components/ui/VChart.vue'
import { CHART_COLORS, categoryAxis, grid, tooltip, valueAxis } from '@/utils/chart'

defineOptions({ name: 'PortraitHours' })

const props = defineProps({
    monthlyHours: { type: Object, default: null },
    monthlyImporting: { type: Boolean, default: false },
    canImportHours: { type: Boolean, default: false },
    templateUrl: { type: Function, required: true },
    fileInputRef: { type: Object, default: null }   // 父组件 composable 里的 ref，子组件把 input DOM 写回去
})

defineEmits(['trigger-import', 'file-change'])

const monthlyStats = computed(() => {
    const m = props.monthlyHours
    if (!m) return []
    return [
        { label: `年度累计课时（${m.year}）`, value: m.total, unit: '课时' },
        { label: '预警线', value: m.threshold, unit: '课时' },
        { label: '状态', value: m.warning ? '未达标' : '已达标', unit: '' },
        { label: '月均课时', value: m.monthAvg, unit: '课时' }
    ]
})

const monthlyChartOption = computed(() => {
    const months = props.monthlyHours?.months || []
    return {
        tooltip: { ...tooltip, trigger: 'axis' },
        grid: grid(48, 20, 24, 28),
        xAxis: categoryAxis(months.map(m => m.month + '月')),
        yAxis: valueAxis({ name: '课时', nameTextStyle: { color: '#6e7b87', fontSize: 11 } }),
        series: [{
            type: 'bar',
            data: months.map(m => Number(m.hours)),
            barWidth: '55%',
            itemStyle: { color: CHART_COLORS[0], borderRadius: [3, 3, 0, 0] }
        }]
    }
})

function cumulative(idx) {
    const months = props.monthlyHours?.months || []
    return months.slice(0, idx + 1).reduce((a, b) => a + Number(b.hours), 0).toFixed(1)
}
</script>

<template>
  <div class="flex flex-col gap-5">
    <div class="toolbar">
      <span class="hint">预警规则：专任教师年度累计 &lt; 200 课时、兼课教师 &lt; 60 课时触发预警。</span>
      <span class="toolbar__spacer"></span>
      <a
        v-if="props.canImportHours"
        :href="props.templateUrl()"
        class="link-btn"
      >下载导入模板</a>
      <template v-if="props.canImportHours">
        <input
          :ref="(el) => { if (el && props.fileInputRef) props.fileInputRef.value = el }"
          type="file"
          accept=".xlsx,.xls"
          class="hidden"
          @change="$emit('file-change', $event.target)"
        />
        <AppButton
          size="sm"
          :loading="props.monthlyImporting"
          @click="$emit('trigger-import')"
        >
          导入 Excel
        </AppButton>
      </template>
    </div>

    <div
      v-if="props.monthlyHours"
      class="stat-grid"
    >
      <StatCard
        v-for="s in monthlyStats"
        :key="s.label"
        :label="s.label"
        :value="s.value"
        :unit="s.unit"
      />
    </div>

    <section
      v-if="props.monthlyHours"
      class="card"
    >
      <div class="card__body">
        <div class="toolbar mb-3">
          <div
            class="sec-head"
            style="flex: 1; margin-bottom: 0"
          >
            <span class="sec-no">01</span><span class="sec-head__text">每月课时汇总</span>
          </div>
          <AppTag
            :type="props.monthlyHours.warning ? 'danger' : 'ok'"
            :text="props.monthlyHours.warningText"
          />
        </div>
        <VChart
          :option="monthlyChartOption"
          height="260px"
        />
      </div>
    </section>

    <section
      v-if="props.monthlyHours"
      class="card"
    >
      <div class="card__body">
        <div class="sec-head">
          <span class="sec-no">02</span><span class="sec-head__text">月度明细</span>
        </div>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>月份</th>
                <th class="is-num">
                  当月课时
                </th>
                <th class="is-num">
                  累计课时
                </th>
                <th>备注</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(m, idx) in props.monthlyHours.months"
                :key="m.month"
              >
                <td class="mono">
                  {{ m.month }} 月
                </td>
                <td class="is-num is-strong">
                  {{ m.hours }}
                </td>
                <td class="is-num">
                  {{ cumulative(idx) }}
                </td>
                <td class="muted">
                  {{ Number(m.hours) === 0 ? '无记录' : '' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <div
      v-if="!props.monthlyHours"
      class="card"
    >
      <EmptyState
        title="暂无课时数据"
        hint="数据维护页可通过 Excel 导入月度课时。"
      />
    </div>
  </div>
</template>
