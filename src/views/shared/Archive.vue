<script setup>
// @author skye17
// 历史档案（部门管理端 / 校级管理端共用）
// 校级：全校教师档案汇总（dept 传空）；部门：本部门教师档案汇总（dept 传本部门）
// 数据源：GET /api/dept/stats，含每位教师的综合得分与等级；关键词前端过滤、前端分页
// 操作：查看画像（复用画像弹窗）+ 导出 CSV
defineOptions({ name: 'Archive' })

import { computed, onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import Pagination from '@/components/ui/Pagination.vue'
import TeacherPortraitModal from '@/components/domain/TeacherPortraitModal.vue'
import { getDeptStats } from '@/api/dept'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { downloadCsv } from '@/utils/csv'
import { dash, levelType } from '@/utils/format'

const auth = useAuthStore()
const ui = useUiStore()

const isAdmin = computed(() => auth.role === 'admin')
const scopeName = computed(() => (isAdmin.value ? '全校' : auth.user?.dept || '本部门'))

const stats = ref(null)
const loading = ref(false)
const keyword = ref('')
const pageNum = ref(1)
const pageSize = 10

const portraitOpen = ref(false)
const portraitEmpNo = ref('')

async function load() {
    loading.value = true
    try {
        stats.value = await getDeptStats(isAdmin.value ? '' : auth.user?.dept || '')
        pageNum.value = 1
    } catch (e) {
        ui.error(e.message)
        stats.value = null
    } finally {
        loading.value = false
    }
}

// 按关键词过滤后的档案列表（前端过滤，姓名/工号均可匹配）
const rows = computed(() => {
    const list = stats.value?.teachers || []
    const kw = keyword.value.trim().toLowerCase()
    if (!kw) return list
    return list.filter(t =>
        (t.name || '').toLowerCase().includes(kw) || (t.empNo || '').toLowerCase().includes(kw))
})

const pages = computed(() => Math.max(1, Math.ceil(rows.value.length / pageSize)))
const pageRows = computed(() =>
    rows.value.slice((pageNum.value - 1) * pageSize, pageNum.value * pageSize))

watch(pages, p => {
    if (pageNum.value > p) pageNum.value = p
})

function search() {
    pageNum.value = 1
}

function reset() {
    keyword.value = ''
    search()
}

function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
}

function openPortrait(row) {
    portraitEmpNo.value = row.empNo
    portraitOpen.value = true
}

// 等级着色统一走语义 CSS 变量，页面不写死色值
function levelColor(level) {
    if (level === '优秀') return 'var(--ok)'
    if (level === '待提升') return 'var(--danger)'
    if (level === '良好') return 'var(--navy)'
    return 'var(--ink-3)'
}

// 导出 CSV：导出当前筛选后的全部档案（不受分页影响）
function download() {
    const list = rows.value
    if (!list.length) {
        ui.warn('暂无可导出的数据')
        return
    }
    const header = ['工号', '姓名', '部门', '职称', '教龄', '学历', '综合得分', '等级']
    const data = list.map(t => [
        t.empNo, t.name, t.dept, t.title,
        t.teachYears != null ? `${t.teachYears} 年` : '',
        t.education, t.total ?? '', t.level
    ])
    downloadCsv(`${scopeName.value}教师历史档案`, header, data)
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="历史档案"
      :sub="`${scopeName}教师档案汇总 · 2025-2026 学年第二学期（每页 10 人）`"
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
        <AppButton
          size="sm"
          :disabled="loading"
          @click="download"
        >
          导出 CSV
        </AppButton>
      </template>
    </PageHeader>

    <div
      class="card"
      style="margin-bottom: var(--gap-4)"
    >
      <div
        class="filter"
        style="border-bottom: 0"
      >
        <input
          v-model="keyword"
          class="input"
          placeholder="搜索姓名/工号"
          style="min-width: 200px"
          @keyup.enter="search"
        />
        <AppButton
          variant="outline"
          size="sm"
          @click="search"
        >
          查询
        </AppButton>
        <AppButton
          variant="ghost"
          size="sm"
          @click="reset"
        >
          重置
        </AppButton>
        <span class="toolbar__spacer"></span>
        <span class="hint">共 {{ rows.length }} 人{{ isAdmin ? ' · 含所属部门' : '' }}</span>
      </div>
    </div>

    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="6"
      />
      <EmptyState
        v-else-if="!rows.length"
        title="暂无档案数据"
        hint="评分与档案录入后自动汇总"
      />

      <template v-else>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>工号</th>
                <th>姓名</th>
                <th v-if="isAdmin">
                  所属部门
                </th>
                <th>职称</th>
                <th class="is-num">
                  教龄
                </th>
                <th>学历</th>
                <th class="is-num">
                  综合得分
                </th>
                <th>等级</th>
                <th style="text-align: right">
                  操作
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="t in pageRows"
                :key="t.empNo"
              >
                <td class="mono">
                  {{ dash(t.empNo) }}
                </td>
                <td class="is-strong">
                  {{ t.name || '-' }}
                </td>
                <td v-if="isAdmin">
                  {{ t.dept || '-' }}
                </td>
                <td>{{ t.title || '-' }}</td>
                <td class="is-num mono">
                  {{ t.teachYears != null ? `${t.teachYears} 年` : '-' }}
                </td>
                <td>{{ t.education || '-' }}</td>
                <td
                  class="is-num is-strong"
                  :style="{ color: levelColor(t.level) }"
                >
                  {{ dash(t.total) }}
                </td>
                <td>
                  <AppTag
                    :type="levelType(t.level)"
                    :text="t.level || '-'"
                  />
                </td>
                <td>
                  <div
                    class="row-actions"
                    style="justify-content: flex-end"
                  >
                    <button
                      class="link-btn"
                      @click="openPortrait(t)"
                    >
                      查看画像
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pagination
          :total="rows.length"
          :page="pageNum"
          :pages="pages"
          :page-size="pageSize"
          @change="goPage"
        />
      </template>
    </div>

    <TeacherPortraitModal
      v-model:open="portraitOpen"
      :emp-no="portraitEmpNo"
    />
  </div>
</template>
