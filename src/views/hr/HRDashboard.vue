<script setup>
// @author skye17
// 人事管理员 - 师资总览（只读）
// 数据源：GET /api/dept/stats（不传 dept = 全校口径），人事只看结果，不提供任何维护入口
defineOptions({ name: 'HrDashboard' })

import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import StatCard from '@/components/ui/StatCard.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { getDeptStats } from '@/api/dept'
import { useUiStore } from '@/stores/ui'
import { pct } from '@/utils/format'

const ui = useUiStore()

const stats = ref(null)
const loading = ref(false)

const warningCount = computed(() => {
    const s = stats.value
    return s ? (s.heavy || 0) + (s.medium || 0) + (s.light || 0) : 0
})

const dims = computed(() => stats.value?.avgScores || [])

async function load() {
    loading.value = true
    try {
        stats.value = await getDeptStats()
    } catch (e) {
        ui.error(e.message)
        stats.value = null
    } finally {
        loading.value = false
    }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader
      title="师资总览"
      sub="全校青年教师评价与预警概况（只读）。审核事项请前往「审核中心」处理。"
    >
      <template #actions>
        <AppButton
          variant="outline"
          size="sm"
          :loading="loading"
          @click="load"
        >
          刷新
        </AppButton>
      </template>
    </PageHeader>

    <LoadingBlock
      v-if="loading"
      :rows="4"
    />

    <template v-else-if="stats">
      <div class="grid grid-cols-1 md:grid-cols-4 gap-4 mb-5 stagger">
        <StatCard
          label="全校教师"
          :value="stats.schoolTeacherCount"
          unit="人"
          meta="在册青年教师"
        />
        <StatCard
          label="达标人数"
          :value="stats.passCount"
          unit="人"
          :meta="`达标率 ${pct(stats.passCount, stats.schoolTeacherCount)}`"
        />
        <StatCard
          label="优秀人数"
          :value="stats.excellentCount"
          unit="人"
          :meta="`优秀率 ${pct(stats.excellentCount, stats.schoolTeacherCount)}`"
        />
        <StatCard
          label="预警人数"
          :value="warningCount"
          unit="人"
          meta="含重度 / 中度 / 轻度"
        />
      </div>

      <div class="card">
        <div class="sec-head">
          <span class="sec-no">01</span>
          <span class="sec-head__text">五维平均分（全校）</span>
        </div>
        <EmptyState
          v-if="!dims.length"
          title="暂无评分数据"
          hint="评分生成后这里会展示各维度平均分"
        />
        <div
          v-else
          class="table-wrap"
        >
          <table class="data-table">
            <thead>
              <tr>
                <th>维度</th>
                <th class="is-num">
                  平均分
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="d in dims"
                :key="d.dim"
              >
                <td class="is-strong">
                  {{ d.dim }}
                </td>
                <td class="is-num mono">
                  {{ d.schoolAvg ?? '-' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>

    <EmptyState
      v-else
      title="暂无统计数据"
      hint="点击刷新重试，或联系校级管理员检查数据"
    />
  </div>
</template>
