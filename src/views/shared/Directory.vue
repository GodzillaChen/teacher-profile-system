<script setup>
// @author skye17
// 教师信息（部门管理端独立页 + 系统管理页内嵌共用）
// 数据源：GET /api/teachers（服务端分页 + 关键词/部门/职称/学历筛选）
// 权限：部门管理者锁定本部门，且不能新增、导入、删除；校级可新增、批量导入、删除
defineOptions({ name: 'DeptDirectory' })

import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import Pagination from '@/components/ui/Pagination.vue'
import TeacherInfoModal from '@/components/domain/TeacherInfoModal.vue'
import ImportModal from '@/components/domain/ImportModal.vue'
import { listTeachers, deleteTeacher } from '@/api/teacher'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { educations, titles } from '@/data/constants'
import { dash } from '@/utils/format'

defineProps({ embedded: { type: Boolean, default: false } })

const auth = useAuthStore()
const ui = useUiStore()

const isDept = computed(() => auth.role === 'dept')

const records = ref([])
const total = ref(0)
const pages = ref(1)
const loading = ref(false)

const keyword = ref('')
// 部门管理者固定为本部门，避免越权查看其他部门
const dept = ref(isDept.value ? auth.user?.dept || '' : '')
const title = ref('')
const education = ref('')
const pageNum = ref(1)
const pageSize = 10

const infoOpen = ref(false)
const infoMode = ref('view') // add / edit / view
const infoTeacher = ref({})
const importOpen = ref(false)

async function load() {
    loading.value = true
    try {
        const data = await listTeachers({
            pageNum: pageNum.value,
            pageSize,
            keyword: keyword.value || undefined,
            dept: dept.value || undefined,
            title: title.value || undefined,
            education: education.value || undefined
        })
        records.value = data.records || []
        total.value = data.total || 0
        pages.value = data.pages || 1
    } catch (e) {
        ui.error(e.message)
        records.value = []
        total.value = 0
        pages.value = 1
    } finally {
        loading.value = false
    }
}

// 条件查询：重置到第 1 页再查（改条件后原页码可能已越界）
function search() {
    pageNum.value = 1
    load()
}

function reset() {
    keyword.value = ''
    dept.value = isDept.value ? auth.user?.dept || '' : ''
    title.value = ''
    education.value = ''
    search()
}

function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
    load()
}

function openAdd() {
    infoMode.value = 'add'
    infoTeacher.value = {}
    infoOpen.value = true
}

function openFor(row, mode) {
    infoMode.value = mode
    infoTeacher.value = row
    infoOpen.value = true
}

async function remove(row) {
    const ok = await ui.confirm({
        title: '删除教师档案',
        description: `确定删除教师「${row.name}」（${row.empNo}）吗？删除后不可恢复。`,
        confirmText: '删除',
        danger: true
    })
    if (!ok) return
    try {
        await deleteTeacher(row.id, auth.user?.userId)
        ui.success('教师档案已删除')
        // 当前页只剩最后一条时回退一页
        if (records.value.length === 1 && pageNum.value > 1) pageNum.value--
        load()
    } catch (e) {
        ui.error(e.message)
    }
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      v-if="!embedded"
      title="教师信息"
      :sub="isDept
        ? `仅可查看与编辑本部门（${auth.user?.dept || '-'}）教师档案，不能新增、导入或删除`
        : '全校教师档案的查询、维护与批量导入'"
    >
      <template #actions>
        <template v-if="!isDept">
          <AppButton
            variant="outline"
            size="sm"
            @click="importOpen = true"
          >
            批量导入
          </AppButton>
          <AppButton
            size="sm"
            @click="openAdd"
          >
            新增教师
          </AppButton>
        </template>
      </template>
    </PageHeader>

    <!-- 内嵌到系统管理页时，标题由外层提供，这里只保留操作按钮 -->
    <div
      v-else
      class="toolbar"
      style="margin-bottom: var(--gap-4); justify-content: flex-end"
    >
      <template v-if="!isDept">
        <AppButton
          variant="outline"
          size="sm"
          @click="importOpen = true"
        >
          批量导入
        </AppButton>
        <AppButton
          size="sm"
          @click="openAdd"
        >
          新增教师
        </AppButton>
      </template>
      <span
        v-else
        class="hint"
      >仅可查看与编辑本部门教师信息</span>
    </div>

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
          style="min-width: 180px"
          @keyup.enter="search"
        />
        <select
          v-model="dept"
          class="select"
          :disabled="isDept"
        >
          <option value="">
            全部部门
          </option>
          <option
            v-for="d in auth.deptList"
            :key="d"
            :value="d"
          >
            {{ d }}
          </option>
        </select>
        <select
          v-model="title"
          class="select"
        >
          <option value="">
            全部职称
          </option>
          <option
            v-for="t in titles"
            :key="t"
            :value="t"
          >
            {{ t }}
          </option>
        </select>
        <select
          v-model="education"
          class="select"
        >
          <option value="">
            全部学历
          </option>
          <option
            v-for="e in educations"
            :key="e"
            :value="e"
          >
            {{ e }}
          </option>
        </select>
        <AppButton
          size="sm"
          :loading="loading"
          @click="search"
        >
          查询
        </AppButton>
        <AppButton
          variant="outline"
          size="sm"
          @click="reset"
        >
          重置
        </AppButton>
        <span class="toolbar__spacer"></span>
        <span class="hint">共 {{ total }} 人</span>
      </div>
    </div>

    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="6"
      />
      <EmptyState
        v-else-if="!records.length"
        title="暂无教师档案"
        hint="调整筛选条件，或由校级管理者新增/导入档案"
      />

      <template v-else>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>工号</th>
                <th>姓名</th>
                <th>性别</th>
                <th>部门</th>
                <th>职称</th>
                <th>最高学历</th>
                <th>入职时间</th>
                <th>状态</th>
                <th style="text-align: right">
                  操作
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="u in records"
                :key="u.id"
              >
                <td class="mono">
                  {{ dash(u.empNo) }}
                </td>
                <td class="is-strong">
                  {{ u.name || '-' }}
                </td>
                <td>{{ u.gender || '-' }}</td>
                <td>{{ u.dept || '-' }}</td>
                <td>{{ u.title || '-' }}</td>
                <td>{{ u.education || '-' }}</td>
                <td class="mono">
                  {{ u.employDate || '-' }}
                </td>
                <td>
                  <AppTag
                    :type="u.status === 1 ? 'ok' : 'muted'"
                    :text="u.status === 1 ? '在职' : '停用'"
                  />
                </td>
                <td>
                  <div
                    class="row-actions"
                    style="justify-content: flex-end"
                  >
                    <button
                      class="link-btn"
                      @click="openFor(u, 'view')"
                    >
                      查看
                    </button>
                    <button
                      class="link-btn"
                      @click="openFor(u, 'edit')"
                    >
                      编辑
                    </button>
                    <button
                      v-if="!isDept"
                      class="link-btn link-btn--danger"
                      @click="remove(u)"
                    >
                      删除
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pagination
          :total="total"
          :page="pageNum"
          :pages="pages"
          :page-size="pageSize"
          @change="goPage"
        />
      </template>
    </div>

    <TeacherInfoModal
      v-model:open="infoOpen"
      :mode="infoMode"
      :teacher="infoTeacher"
      @saved="load"
    />
    <ImportModal
      v-model:open="importOpen"
      @imported="load"
    />
  </div>
</template>
