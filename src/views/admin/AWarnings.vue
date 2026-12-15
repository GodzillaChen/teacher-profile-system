<script setup>
// @author skye17
// 校级管理端 - 全校预警总览
// 数据来源：GET /api/dept/stats（不传部门 = 全校）
//   warnTeachers：按等级（heavy/medium/light）与触发维度原因统计
//   teachers：用于把预警教师归属到部门
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { getDimensions } from '@/api/meta.js'
import { getDeptStats } from '@/api/dept.js'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { pct } from '@/utils/format'

defineOptions({ name: 'AdminWarnings' })

const auth = useAuthStore()
const ui = useUiStore()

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
            // 维度接口失败保留默认维度
        }
        stats.value = await getDeptStats() // 全校
    } catch (e) {
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)

// 各维度预警人次：统计预警教师的原因里提到的维度（原因以维度名开头）
const warnCounts = computed(() => dimensions.value.map(d =>
    (stats.value?.warnTeachers || []).filter(w =>
        (w.reasons || []).some(r => String(r).startsWith(d))).length))

const warnTotal = computed(() => warnCounts.value.reduce((a, b) => a + b, 0))

// 各部门预警统计：按教师的部门归属聚合重度 / 中度 / 轻度
const rows = computed(() => {
    const s = stats.value
    if (!s) return []
    const deptOf = new Map((s.teachers || []).map(t => [t.empNo, t.dept]))
    const groups = {}
    auth.deptList.forEach(d => { groups[d] = { d, h: 0, m: 0, l: 0, n: 0 } })
    ;(s.teachers || []).forEach(t => {
        if (groups[t.dept]) groups[t.dept].n++
    })
    ;(s.warnTeachers || []).forEach(w => {
        const g = groups[deptOf.get(w.empNo)]
        if (!g) return
        if (w.level === 'heavy') g.h++
        else if (w.level === 'medium') g.m++
        else if (w.level === 'light') g.l++
    })
    return auth.deptList.map(d => {
        const g = groups[d]
        const t = g.h + g.m + g.l
        return {
            d,
            h: g.h,
            m: g.m,
            l: g.l,
            t,
            r: pct(t, g.n)
        }
    })
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="全校预警总览"
      sub="各维度、各部门预警分布，数据由评分与业务数据实时统计"
    >
      <template #actions>
        <span class="hint">预警人次合计 {{ warnTotal }}</span>
      </template>
    </PageHeader>

    <div class="sec-head">
      <span class="sec-no">01</span>
      <span class="sec-head__text">维度预警人次</span>
    </div>

    <div
      v-if="loading"
      class="card mb-5"
    >
      <LoadingBlock
        :rows="3"
        height="24px"
      />
    </div>
    <div
      v-else
      class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-5 gap-4 mb-5 stagger"
    >
      <StatCard
        v-for="(dim, idx) in dimensions"
        :key="dim"
        :label="dim"
        :value="warnCounts[idx]"
        unit="人次"
        meta="触发该维度预警"
      />
    </div>

    <div class="sec-head">
      <span class="sec-no">02</span>
      <span class="sec-head__text">各部门预警人数</span>
    </div>

    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="5"
      />
      <EmptyState
        v-else-if="!rows.length"
        title="暂无预警统计"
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
                重度
              </th>
              <th style="text-align: right">
                中度
              </th>
              <th style="text-align: right">
                轻度
              </th>
              <th style="text-align: right">
                合计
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
              <td
                class="is-num mono is-strong"
                style="color: var(--danger)"
              >
                {{ x.h }}
              </td>
              <td
                class="is-num mono is-strong"
                style="color: var(--warn)"
              >
                {{ x.m }}
              </td>
              <td
                class="is-num mono is-strong"
                style="color: var(--navy)"
              >
                {{ x.l }}
              </td>
              <td class="is-num mono is-strong">
                {{ x.t }}
              </td>
              <td class="is-num mono">
                {{ x.r }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="card__foot">
        <span class="hint">预警率 = 该部门预警人次 / 该部门教师数；同一教师可能触发多个维度。</span>
      </div>
    </div>
  </div>
</template>
