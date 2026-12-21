<script setup>
// @author skye17
// 部门管理端 - 报表导出
// 数据源：GET /api/dept/stats?dept=本部门 的 teachers（教师明细）与 warnTeachers（预警清单）
// 「生成报表」= 浏览器打印当前报表区，可在打印对话框里另存为 PDF
// 打印样式已在 base.css 全局处理（隐藏 rail / topbar / page-head / filter / .no-print）
defineOptions({ name: 'DeptExport' })

import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { getDeptStats } from '@/api/dept'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { dash, warnLevel } from '@/utils/format'

const auth = useAuthStore()
const ui = useUiStore()

const stats = ref(null)
const loading = ref(false)
const reportType = ref('summary') // summary 汇总表 / warn 预警清单

const deptName = computed(() => auth.user?.dept || '')
const reportTitle = computed(() =>
    reportType.value === 'summary' ? '部门师资评价汇总表' : '预警人员清单')

const today = new Date().toLocaleDateString('zh-CN')
const teachers = computed(() => stats.value?.teachers || [])
const warnTeachers = computed(() => stats.value?.warnTeachers || [])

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

// 生成报表：调用浏览器打印（可另存为 PDF）
function printReport() {
    window.print()
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="报表导出"
      :sub="`${deptName} · 生成并打印本部门师资报表，打印对话框中可另存为 PDF`"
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
      class="toolbar no-print"
      style="margin-bottom: var(--gap-4)"
    >
      <div class="segment">
        <button
          class="segment__item"
          :class="{ 'is-active': reportType === 'summary' }"
          @click="reportType = 'summary'"
        >
          部门师资评价汇总表
        </button>
        <button
          class="segment__item"
          :class="{ 'is-active': reportType === 'warn' }"
          @click="reportType = 'warn'"
        >
          预警人员清单
        </button>
      </div>
      <span class="toolbar__spacer"></span>
      <AppButton
        :disabled="loading"
        @click="printReport"
      >
        生成报表
      </AppButton>
    </div>

    <!-- 打印区：浏览器打印只输出这块内容 -->
    <div class="card">
      <div class="card__body">
        <div style="text-align: center; margin-bottom: var(--gap-5)">
          <div style="font-family: var(--font-display); font-size: 20px; font-weight: 600; color: var(--navy)">
            {{ reportTitle }}
          </div>
          <div
            class="hint"
            style="margin-top: 6px"
          >
            {{ deptName }} · 2025-2026 学年第二学期 · 生成日期 {{ today }}
          </div>
        </div>

        <LoadingBlock
          v-if="loading"
          :rows="6"
        />

        <template v-else-if="reportType === 'summary'">
          <EmptyState
            v-if="!teachers.length"
            title="暂无数据"
            hint="本部门教师档案与评分录入后自动生成本表"
          />
          <div
            v-else
            class="table-wrap"
          >
            <table class="data-table">
              <thead>
                <tr>
                  <th>工号</th>
                  <th>姓名</th>
                  <th>职称</th>
                  <th class="is-num">
                    教龄
                  </th>
                  <th>学历</th>
                  <th class="is-num">
                    综合得分
                  </th>
                  <th>等级</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="t in teachers"
                  :key="t.empNo"
                >
                  <td class="mono">
                    {{ dash(t.empNo) }}
                  </td>
                  <td class="is-strong">
                    {{ t.name || '-' }}
                  </td>
                  <td>{{ t.title || '-' }}</td>
                  <td class="is-num mono">
                    {{ t.teachYears != null ? `${t.teachYears} 年` : '-' }}
                  </td>
                  <td>{{ t.education || '-' }}</td>
                  <td class="is-num is-strong">
                    {{ dash(t.total) }}
                  </td>
                  <td>{{ t.level || '-' }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </template>

        <template v-else>
          <EmptyState
            v-if="!warnTeachers.length"
            title="本部门暂无预警教师"
          />
          <div
            v-else
            class="table-wrap"
          >
            <table class="data-table">
              <thead>
                <tr>
                  <th>工号</th>
                  <th>姓名</th>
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
                  v-for="w in warnTeachers"
                  :key="w.empNo"
                >
                  <td class="mono">
                    {{ dash(w.empNo) }}
                  </td>
                  <td class="is-strong">
                    {{ w.name || '-' }}
                  </td>
                  <td>{{ w.title || '-' }}</td>
                  <td class="is-num is-strong">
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
        </template>
      </div>
    </div>

    <div
      class="note no-print"
      style="margin-top: var(--gap-4)"
    >
      <div>
        <div class="note__title">
          打印提示
        </div>
        <p style="margin-top: 2px">
          点击「生成报表」打开浏览器打印对话框，选择「另存为 PDF」即可保存留档；页眉、筛选条与按钮不会被打印。
        </p>
      </div>
    </div>
  </div>
</template>
