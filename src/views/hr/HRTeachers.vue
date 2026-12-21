<script setup>
// @author skye17
// 人事管理员 - 教师档案查询（只读）
// 数据源：GET /api/teachers（hr 具备 profile:read=ALL，可跨部门查询）
// 只读页面：不提供新增/导入/删除/编辑入口，档案维护仍归部门与校级
defineOptions({ name: 'HrTeachers' })

import { onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import Pagination from '@/components/ui/Pagination.vue'
import TeacherPortraitModal from '@/components/domain/TeacherPortraitModal.vue'
import { listTeachers } from '@/api/teacher'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { dash } from '@/utils/format'

const auth = useAuthStore()
const ui = useUiStore()

const records = ref([])
const total = ref(0)
const pages = ref(1)
const loading = ref(false)

const keyword = ref('')
const dept = ref('')
const pageNum = ref(1)
const pageSize = 10

const portraitOpen = ref(false)
const portraitEmpNo = ref('')

async function load() {
    loading.value = true
    try {
        const data = await listTeachers({
            pageNum: pageNum.value,
            pageSize,
            keyword: keyword.value || undefined,
            dept: dept.value || undefined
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

// 条件变化后从第 1 页重新查询，避免原页码越界
function search() {
    pageNum.value = 1
    load()
}

function reset() {
    keyword.value = ''
    dept.value = ''
    search()
}

function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
    load()
}

function openPortrait(row) {
    portraitEmpNo.value = row.empNo
    portraitOpen.value = true
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader
      title="教师档案查询"
      sub="全校青年教师档案（只读），可按姓名 / 工号 / 部门检索"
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

    <div class="card">
      <div class="filter">
        <input
          v-model="keyword"
          class="input"
          placeholder="搜索姓名/工号"
          style="min-width: 200px"
          @keyup.enter="search"
        />
        <select
          v-model="dept"
          class="select"
          @change="search"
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

      <LoadingBlock
        v-if="loading"
        :rows="5"
      />
      <EmptyState
        v-else-if="!records.length"
        title="暂无教师档案"
        hint="请调整筛选条件后重试"
      />

      <template v-else>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>工号</th>
                <th>姓名</th>
                <th>部门</th>
                <th>职称</th>
                <th class="is-num">
                  教龄
                </th>
                <th>学历</th>
                <th style="text-align: right">
                  操作
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="t in records"
                :key="t.empNo"
              >
                <td class="mono">
                  {{ dash(t.empNo) }}
                </td>
                <td class="is-strong">
                  {{ t.name || '-' }}
                </td>
                <td>{{ t.dept || '-' }}</td>
                <td>{{ t.title || '-' }}</td>
                <td class="is-num mono">
                  {{ t.teachYears != null ? `${t.teachYears} 年` : '-' }}
                </td>
                <td>{{ t.education || '-' }}</td>
                <td>
                  <div
                    class="row-actions"
                    style="justify-content: flex-end"
                  >
                    <button
                      class="link-btn"
                      @click="openPortrait(t)"
                    >
                      查看详情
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

    <TeacherPortraitModal
      v-model:open="portraitOpen"
      :emp-no="portraitEmpNo"
    />
  </div>
</template>
