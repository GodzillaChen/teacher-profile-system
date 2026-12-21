<script setup>
// @author skye17
// 部门管理端 - 预警人员清单
// 数据源：GET /api/dept/stats?dept=本部门 的 warnTeachers（后端按综合分与维度得分判定）
// 等级：重度（任一维度 <60）→ 中度（任一维度 60~70）→ 轻度（综合分 70~75）
defineOptions({ name: 'DeptWarnings' })

import { computed, onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import Pagination from '@/components/ui/Pagination.vue'
import { getDeptStats } from '@/api/dept'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { dash, warnLevel } from '@/utils/format'

const auth = useAuthStore()
const ui = useUiStore()

const stats = ref(null)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = 10

const deptName = computed(() => auth.user?.dept || '')
const warnList = computed(() => stats.value?.warnTeachers || [])
const pages = computed(() => Math.max(1, Math.ceil(warnList.value.length / pageSize)))
const pageRows = computed(() =>
    warnList.value.slice((pageNum.value - 1) * pageSize, pageNum.value * pageSize))

// 翻页后若越界自动回退
watch(pages, p => {
    if (pageNum.value > p) pageNum.value = p
})

async function load() {
    loading.value = true
    try {
        stats.value = await getDeptStats(deptName.value)
        pageNum.value = 1
    } catch (e) {
        ui.error(e.message)
        stats.value = null
    } finally {
        loading.value = false
    }
}

function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="预警人员清单"
      :sub="`${deptName} · 本部门预警教师（每页 10 人），等级依据维度得分与综合得分判定`"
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

    <div
      class="grid grid-cols-1 md:grid-cols-3 gap-4 stagger"
      style="margin-bottom: var(--gap-5)"
    >
      <StatCard
        label="重度预警"
        :value="stats?.heavy ?? 0"
        unit="人"
        meta="任一维度低于 60 分"
      />
      <StatCard
        label="中度预警"
        :value="stats?.medium ?? 0"
        unit="人"
        meta="任一维度处于 60~70 分"
      />
      <StatCard
        label="轻度预警"
        :value="stats?.light ?? 0"
        unit="人"
        meta="综合得分处于 70~75 分"
      />
    </div>

    <div class="sec-head">
      <span class="sec-no">01</span><span class="sec-head__text">预警明细</span>
    </div>

    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="5"
      />
      <EmptyState
        v-else-if="!warnList.length"
        title="本部门暂无预警教师"
        hint="预警由后端按综合得分与各维度得分自动判定"
      />

      <template v-else>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>序号</th>
                <th>姓名</th>
                <th>工号</th>
                <th>职称</th>
                <th class="is-num">
                  综合得分
                </th>
                <th>等级</th>
                <th>预警原因</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(w, idx) in pageRows"
                :key="w.empNo"
              >
                <td
                  class="mono"
                  style="color: var(--ink-4)"
                >
                  {{ (pageNum - 1) * pageSize + idx + 1 }}
                </td>
                <td class="is-strong">
                  {{ w.name || '-' }}
                </td>
                <td class="mono">
                  {{ dash(w.empNo) }}
                </td>
                <td>{{ w.title || '-' }}</td>
                <td
                  class="is-num is-strong"
                  style="color: var(--navy)"
                >
                  {{ dash(w.total) }}
                </td>
                <td>
                  <AppTag
                    :type="warnLevel(w.level).type"
                    :text="warnLevel(w.level).text"
                  />
                </td>
                <td style="font-size: var(--text-xs); color: var(--ink-3)">
                  {{ (w.reasons || []).join('、') || '-' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pagination
          :total="warnList.length"
          :page="pageNum"
          :pages="pages"
          :page-size="pageSize"
          @change="goPage"
        />
      </template>
    </div>
  </div>
</template>
