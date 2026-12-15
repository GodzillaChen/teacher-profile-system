<script setup>
// @author skye17
// 校级管理端 - 个体画像抽查：全校教师画像检索（服务端分页，每页 10 条）
// 列表接口 GET /api/teachers；综合得分与等级需展开画像查看，列表不造数
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import Pagination from '@/components/ui/Pagination.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import TeacherPortraitModal from '@/components/domain/TeacherPortraitModal.vue'
import { listTeachers } from '@/api/teacher.js'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

defineOptions({ name: 'AdminTeachers' })

const auth = useAuthStore()
const ui = useUiStore()

const teachers = ref([])
const total = ref(0)
const pages = ref(1)
const loading = ref(false)

const keyword = ref('')
const dept = ref('')
const pageNum = ref(1)
const pageSize = 10

const portraitOpen = ref(false)
const detailEmpNo = ref('')

async function load() {
    loading.value = true
    try {
        const data = await listTeachers({
            pageNum: pageNum.value,
            pageSize,
            keyword: keyword.value || undefined,
            dept: dept.value || undefined
        })
        teachers.value = data.records || []
        total.value = data.total || 0
        pages.value = data.pages || 1
    } catch (e) {
        ui.error(e.message)
        teachers.value = []
        total.value = 0
        pages.value = 1
    } finally {
        loading.value = false
    }
}
onMounted(load)

// 查询 / 重置都回到第 1 页，避免原页码越界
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
    pageNum.value = p
    load()
}

function openDetail(row) {
    detailEmpNo.value = row.empNo
    portraitOpen.value = true
}
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="个体画像抽查"
      sub="全校教师画像检索，每页 10 人；综合得分请进入画像详情查看"
    >
      <template #actions>
        <span class="hint">共 {{ total }} 位教师</span>
      </template>
    </PageHeader>

    <div class="sec-head">
      <span class="sec-no">01</span>
      <span class="sec-head__text">教师检索</span>
    </div>

    <div class="card">
      <div class="filter">
        <div class="filter__field">
          <label for="teacher-kw">关键词</label>
          <input
            id="teacher-kw"
            v-model="keyword"
            class="input"
            placeholder="姓名 / 工号"
            @keyup.enter="search"
          />
        </div>
        <div class="filter__field">
          <label for="teacher-dept">部门</label>
          <select
            id="teacher-dept"
            v-model="dept"
            class="select"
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
        </div>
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
      </div>

      <LoadingBlock
        v-if="loading"
        :rows="6"
      />
      <EmptyState
        v-else-if="!teachers.length"
        title="暂无教师档案"
        hint="请调整关键词或部门后重新查询"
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
              <th>部门</th>
              <th>职称</th>
              <th style="text-align: right">
                综合得分
                <div
                  class="hint"
                  style="font-weight: 400; letter-spacing: 0; text-transform: none"
                >
                  得分请点击查看详情
                </div>
              </th>
              <th style="text-align: center">
                等级
              </th>
              <th style="text-align: right">
                操作
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="u in teachers"
              :key="u.empNo"
            >
              <td class="mono">
                {{ u.empNo }}
              </td>
              <td class="is-strong">
                {{ u.name }}
              </td>
              <td>{{ u.dept || '—' }}</td>
              <td>{{ u.title || '—' }}</td>
              <td class="is-num mono">
                —
              </td>
              <td style="text-align: center">
                —
              </td>
              <td>
                <div
                  class="row-actions"
                  style="justify-content: flex-end"
                >
                  <button
                    class="link-btn"
                    @click="openDetail(u)"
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
        v-if="!loading && teachers.length"
        :total="total"
        :page="pageNum"
        :pages="pages"
        :page-size="pageSize"
        @change="goPage"
      />
    </div>

    <TeacherPortraitModal
      v-model:open="portraitOpen"
      :emp-no="detailEmpNo"
    />
  </div>
</template>
