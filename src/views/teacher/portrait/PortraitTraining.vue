<script setup>
// @author skye17
// 培训数据页签：培训概览 + 继续教育学时 + 学时分类汇总 + 继续教育记录
// 继续教育上报 / 编辑 / PDF 查看弹窗的 handler 由父组件 composable 提供
import { computed } from 'vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import VChart from '@/components/ui/VChart.vue'
import { auditType } from '@/utils/format'
import { CHART_COLORS, categoryAxis, grid, tooltip, valueAxis } from '@/utils/chart'

defineOptions({ name: 'PortraitTraining' })

const props = defineProps({
    profile: { type: Object, default: null },
    activeMetric: { type: String, default: 'hour' },
    continuing: { type: Object, default: null },
    continuingProgress: { type: Array, default: () => [] },
    eduRecords: { type: Array, default: () => [] },
    canReport: { type: Boolean, default: false },
    eduHourTypes: { type: Array, default: () => [] },
    eduModes: { type: Array, default: () => [] }
})

defineEmits(['open-edu-add', 'open-edu-edit', 'remove-edu', 'open-edu-files'])

const metricMeta = {
    hour: { name: '获得学时', color: CHART_COLORS[0], series: 'hourSeries' },
    credit: { name: '获得学分', color: CHART_COLORS[1], series: 'creditSeries' },
    train: { name: '完成培训', color: CHART_COLORS[2], series: 'trainSeries' },
    course: { name: '完成课程', color: CHART_COLORS[4], series: 'courseSeries' }
}
const metricOptions = [
    { key: 'hour', name: '获得学时' },
    { key: 'credit', name: '获得学分' },
    { key: 'train', name: '完成培训' },
    { key: 'course', name: '完成课程' }
]

const trainingYears = computed(() => props.profile?.years || [])

const trainingSummary = computed(() => {
    const s = props.profile?.summary
    if (!s) return []
    return [
        { label: '累计获得学时', value: s.totalHours + ' 学时' },
        { label: '参与培训项目', value: s.projectCount + ' 项' },
        { label: '培训完成率', value: s.completionRate + '%' }
    ]
})

const trainingChartOption = computed(() => {
    const m = metricMeta[props.activeMetric]
    return {
        tooltip: { ...tooltip, trigger: 'axis', axisPointer: { type: 'shadow' } },
        grid: grid(48, 24, 28, 28),
        xAxis: categoryAxis(trainingYears.value),
        yAxis: valueAxis(),
        series: [{
            name: m.name,
            type: 'bar',
            barWidth: 26,
            data: props.profile?.[m.series] || [],
            itemStyle: { color: m.color, borderRadius: [3, 3, 0, 0] },
            label: { show: true, position: 'top', color: '#6e7b87', fontSize: 11 }
        }]
    }
})

const categoryData = computed(() => props.profile?.categories || [])
const categoryChartOption = computed(() => ({
    color: CHART_COLORS,
    tooltip: { ...tooltip, trigger: 'item' },
    legend: { bottom: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11, color: '#6e7b87' } },
    series: [{
        type: 'pie',
        radius: ['46%', '68%'],
        center: ['50%', '44%'],
        itemStyle: { borderColor: '#ffffff', borderWidth: 2 },
        label: { fontSize: 11, color: '#6e7b87' },
        data: categoryData.value
    }]
}))
</script>

<template>
  <div class="flex flex-col gap-5">
    <!-- 培训概览与近三年对比 -->
    <section class="card">
      <div class="card__body">
        <div class="sec-head">
          <span class="sec-no">01</span><span class="sec-head__text">培训概览与近三年对比</span>
        </div>
        <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div>
            <div
              v-for="s in trainingSummary"
              :key="s.label"
              class="field"
            >
              <div class="field__label">
                {{ s.label }}
              </div>
              <div
                class="field__value mono"
                style="color: var(--navy); font-size: 18px"
              >
                {{ s.value }}
              </div>
            </div>
            <p
              v-if="!trainingSummary.length"
              class="hint"
            >
              暂无培训概览数据。
            </p>
          </div>
          <div class="lg:col-span-2">
            <div class="toolbar mb-3">
              <span class="hint">{{ metricMeta[activeMetric].name }} · 年度序列</span>
              <span class="toolbar__spacer"></span>
              <div class="segment">
                <button
                  v-for="opt in metricOptions"
                  :key="opt.key"
                  class="segment__item"
                  :class="{ 'is-active': activeMetric === opt.key }"
                  @click="$emit('update:activeMetric', opt.key)"
                >
                  {{ opt.name }}
                </button>
              </div>
            </div>
            <VChart
              :option="trainingChartOption"
              height="260px"
            />
          </div>
        </div>
      </div>
    </section>

    <!-- 继续教育学时 -->
    <section class="card">
      <div class="card__body">
        <div class="sec-head">
          <span class="sec-no">02</span><span class="sec-head__text">继续教育学时</span>
        </div>
        <template v-if="continuing">
          <div class="toolbar mb-3">
            <AppTag
              type="navy"
              :text="continuing.teacherType"
            />
            <AppTag
              type="muted"
              :text="`${continuing.year} 年度`"
            />
            <span class="toolbar__spacer"></span>
            <span class="muted">
              年度目标 <b
                class="mono"
                style="color: var(--navy)"
              >{{ continuing.totalTarget }}</b> 学时 ·
              已完成 <b
                class="mono"
                :style="{ color: continuing.warning ? 'var(--danger)' : 'var(--ok)' }"
              >{{ continuing.totalDone }}</b> 学时
              （{{ continuing.completionRate }}%）
            </span>
          </div>
          <div class="flex flex-col gap-3">
            <div
              v-for="p in continuingProgress"
              :key="p.name"
            >
              <div class="flex justify-between mb-1.5">
                <span>{{ p.name }}</span>
                <span class="hint mono">{{ p.done }} / {{ p.target }} 学时</span>
              </div>
              <div class="progress">
                <div
                  class="progress__fill"
                  :class="continuing.warning ? 'is-warn' : 'is-ok'"
                  :style="{ width: (p.target ? Math.min(p.done / p.target * 100, 100) : 0) + '%' }"
                ></div>
              </div>
            </div>
          </div>
          <div
            class="note mt-4"
            :class="continuing.warning ? 'note--danger' : 'note--ok'"
          >
            <div>
              <div class="note__title">
                {{ continuing.warningText }}
              </div>
              <div class="hint mt-1">
                检查点：每年 1 月、7 月；当年累计学时低于 {{ continuing.checkThreshold }} 学时触发预警。
              </div>
            </div>
          </div>
        </template>
        <EmptyState
          v-else
          title="暂无继续教育学时数据"
          hint="培训记录与年度学时目标同步后自动汇总。"
        />
      </div>
    </section>

    <!-- 学时分类汇总 -->
    <section class="card">
      <div class="card__body">
        <div class="sec-head">
          <span class="sec-no">03</span><span class="sec-head__text">学时分类汇总</span>
        </div>
        <VChart
          v-if="categoryData.length"
          :option="categoryChartOption"
          height="240px"
        />
        <EmptyState
          v-else
          title="暂无分类学时"
        />
      </div>
    </section>

    <!-- 继续教育记录 -->
    <section class="card">
      <div class="card__body">
        <div class="toolbar mb-3">
          <div
            class="sec-head"
            style="flex: 1; margin-bottom: 0"
          >
            <span class="sec-no">04</span><span class="sec-head__text">继续教育记录</span>
          </div>
          <AppButton
            v-if="canReport"
            size="sm"
            @click="$emit('open-edu-add')"
          >
            上报记录
          </AppButton>
        </div>
        <p class="hint mb-3">
          学习平台不统一，需手动上报；审核通过后计入继续教育学时。
        </p>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>内容</th>
                <th>平台/单位/机构</th>
                <th>学时</th>
                <th>专业/公共</th>
                <th>线上/线下</th>
                <th>资料</th>
                <th>状态</th>
                <th v-if="canReport">
                  操作
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="eduRecords.length === 0">
                <td :colspan="canReport ? 8 : 7">
                  <EmptyState
                    title="暂无上报记录"
                    :hint="canReport ? '点击右上角「上报记录」提交学习凭证。' : ''"
                  />
                </td>
              </tr>
              <tr
                v-for="r in eduRecords"
                :key="r.id"
              >
                <td class="is-strong">
                  {{ r.content }}
                </td>
                <td>{{ r.platform }}</td>
                <td class="mono">
                  {{ r.hours }} 学时
                </td>
                <td>
                  <AppTag
                    type="navy"
                    :text="r.hourType"
                  />
                </td>
                <td>{{ r.mode }}</td>
                <td>
                  <button
                    class="link-btn"
                    @click="$emit('open-edu-files', r)"
                  >
                    {{ r.fileCount ?? 0 }} 份
                  </button>
                </td>
                <td>
                  <AppTag
                    :type="auditType(r.status)"
                    :text="r.status"
                  />
                  <div
                    v-if="r.status === '已驳回' && r.auditRemark"
                    class="hint mt-1"
                    style="color: var(--danger)"
                  >
                    原因：{{ r.auditRemark }}
                  </div>
                </td>
                <td v-if="canReport">
                  <div
                    v-if="r.status === '待审核' || r.status === '已驳回'"
                    class="row-actions"
                  >
                    <button
                      class="link-btn"
                      @click="$emit('open-edu-edit', r)"
                    >
                      编辑
                    </button>
                    <button
                      class="link-btn link-btn--danger"
                      @click="$emit('remove-edu', r)"
                    >
                      删除
                    </button>
                  </div>
                  <span
                    v-else
                    class="muted"
                  >-</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>
  </div>
</template>
