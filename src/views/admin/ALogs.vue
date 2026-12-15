<script setup>
// @author skye17
// 操作日志（校级管理员）：查看系统全部接口操作，支持按操作人、操作类型、结果和日期筛选
// 数据由后端 OperationLogFilter 自动记录，本页只做查询与详情展示
import { onMounted, reactive, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import AppModal from '@/components/ui/AppModal.vue'
import Pagination from '@/components/ui/Pagination.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { listLogActions, listOperationLogs } from '@/api/log.js'
import { useUiStore } from '@/stores/ui'
import { formatTime, roleName } from '@/utils/format'

defineOptions({ name: 'AdminLogs' })

const ui = useUiStore()

const filters = reactive({ userId: '', action: '', result: '', startDate: '', endDate: '' })
const logs = ref([])
const total = ref(0)
const pages = ref(1)
const pageNum = ref(1)
const pageSize = 15
const loading = ref(false)
const actions = ref([])

const detailOpen = ref(false)
const detail = ref(null)

async function load() {
    loading.value = true
    try {
        const data = await listOperationLogs({ pageNum: pageNum.value, pageSize, ...filters })
        logs.value = data.records || []
        total.value = data.total || 0
        pages.value = data.pages || 1
    } catch (e) {
        ui.error(e.message)
        logs.value = []
        total.value = 0
        pages.value = 1
    } finally {
        loading.value = false
    }
}

function search() {
    pageNum.value = 1
    load()
}

function reset() {
    Object.assign(filters, { userId: '', action: '', result: '', startDate: '', endDate: '' })
    search()
}

function goPage(p) {
    pageNum.value = p
    load()
}

function openDetail(row) {
    detail.value = row
    detailOpen.value = true
}

onMounted(async () => {
    try {
        actions.value = await listLogActions()
    } catch (e) {
        // 下拉项加载失败不影响日志列表
    }
    load()
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="操作日志"
      sub="记录系统全部接口操作，可按操作人、操作类型、结果和日期查询"
    >
      <template #actions>
        <span class="hint">共 {{ total }} 条记录</span>
      </template>
    </PageHeader>

    <div class="sec-head">
      <span class="sec-no">01</span>
      <span class="sec-head__text">筛选条件</span>
    </div>
    <div class="card mb-5">
      <div
        class="filter"
        style="border-bottom: 0"
      >
        <div class="filter__field">
          <label for="log-user">操作人</label>
          <input
            id="log-user"
            v-model="filters.userId"
            class="input"
            placeholder="姓名 / 工号"
            @keyup.enter="search"
          />
        </div>
        <div class="filter__field">
          <label for="log-action">操作类型</label>
          <select
            id="log-action"
            v-model="filters.action"
            class="select"
          >
            <option value="">
              全部操作类型
            </option>
            <option
              v-for="a in actions"
              :key="a"
              :value="a"
            >
              {{ a }}
            </option>
          </select>
        </div>
        <div class="filter__field">
          <label for="log-result">结果</label>
          <select
            id="log-result"
            v-model="filters.result"
            class="select"
          >
            <option value="">
              全部结果
            </option>
            <option value="成功">
              成功
            </option>
            <option value="失败">
              失败
            </option>
          </select>
        </div>
        <div class="filter__field">
          <label for="log-start">起始日期</label>
          <input
            id="log-start"
            v-model="filters.startDate"
            type="date"
            class="input"
          />
        </div>
        <div class="filter__field">
          <label for="log-end">截止日期</label>
          <input
            id="log-end"
            v-model="filters.endDate"
            type="date"
            class="input"
          />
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
    </div>

    <div class="sec-head">
      <span class="sec-no">02</span>
      <span class="sec-head__text">日志明细</span>
    </div>
    <div class="card">
      <LoadingBlock
        v-if="loading"
        :rows="8"
      />
      <EmptyState
        v-else-if="!logs.length"
        title="暂无操作日志"
        hint="请调整筛选条件后重新查询"
      />

      <div
        v-else
        class="table-wrap"
      >
        <table class="data-table">
          <thead>
            <tr>
              <th>时间</th>
              <th>操作人</th>
              <th>角色</th>
              <th>部门</th>
              <th>操作</th>
              <th>请求</th>
              <th>结果</th>
              <th style="text-align: right">
                耗时
              </th>
              <th>IP</th>
              <th style="text-align: right">
                详情
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in logs"
              :key="row.id"
            >
              <td
                class="mono"
                style="white-space: nowrap"
              >
                {{ formatTime(row.createTime) }}
              </td>
              <td>
                <div class="is-strong">
                  {{ row.userName || '—' }}
                </div>
                <div class="hint mono">
                  {{ row.userId || '—' }}
                </div>
              </td>
              <td>{{ roleName(row.role) }}</td>
              <td>{{ row.dept || '—' }}</td>
              <td class="is-strong">
                {{ row.action }}
              </td>
              <td>
                <div class="hint mono">
                  {{ row.method }}
                </div>
                <div
                  class="hint"
                  style="max-width: 220px; word-break: break-all"
                >
                  {{ row.uri }}
                </div>
              </td>
              <td>
                <AppTag
                  :type="row.result === '成功' ? 'ok' : 'danger'"
                  :text="row.result || '—'"
                />
              </td>
              <td class="is-num mono">
                {{ row.durationMs ?? 0 }} ms
              </td>
              <td
                class="mono hint"
                style="white-space: nowrap"
              >
                {{ row.ip || '—' }}
              </td>
              <td>
                <div
                  class="row-actions"
                  style="justify-content: flex-end"
                >
                  <button
                    class="link-btn"
                    @click="openDetail(row)"
                  >
                    查看
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <Pagination
        v-if="!loading && logs.length"
        :total="total"
        :page="pageNum"
        :pages="pages"
        :page-size="pageSize"
        @change="goPage"
      />
    </div>

    <AppModal
      v-model:open="detailOpen"
      title="操作详情"
      sub="请求参数中的密码与令牌已脱敏"
      width="680px"
    >
      <div v-if="detail">
        <div class="detail-grid">
          <div class="field">
            <div class="field__label">
              操作时间
            </div>
            <div class="field__value mono">
              {{ formatTime(detail.createTime) }}
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              操作人
            </div>
            <div class="field__value">
              {{ detail.userName || '—' }}（{{ detail.userId || '—' }}）
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              角色 / 部门
            </div>
            <div class="field__value">
              {{ roleName(detail.role) }} / {{ detail.dept || '—' }}
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              操作名称
            </div>
            <div class="field__value">
              {{ detail.action }}
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              请求
            </div>
            <div
              class="field__value mono"
              style="word-break: break-all"
            >
              {{ detail.method }} {{ detail.uri }}
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              结果
            </div>
            <div class="field__value">
              <AppTag
                :type="detail.result === '成功' ? 'ok' : 'danger'"
                :text="detail.result || '—'"
              />
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              耗时
            </div>
            <div class="field__value mono">
              {{ detail.durationMs ?? 0 }} ms
            </div>
          </div>
          <div class="field">
            <div class="field__label">
              IP
            </div>
            <div class="field__value mono">
              {{ detail.ip || '—' }}
            </div>
          </div>
        </div>

        <div class="mt-4">
          <div class="field-label">
            请求参数
          </div>
          <pre class="log-pre">{{ detail.params || '无' }}</pre>
        </div>

        <div
          v-if="detail.message"
          class="mt-4"
        >
          <div class="field-label">
            失败原因
          </div>
          <div class="note note--danger">
            {{ detail.message }}
          </div>
        </div>
        <div
          v-else
          class="mt-4 hint"
        >
          本次操作无失败信息
        </div>
      </div>
    </AppModal>
  </div>
</template>

<style scoped>
.log-pre {
    margin: 0;
    padding: 12px 14px;
    max-height: 260px;
    overflow: auto;
    background: var(--surface-tint);
    border: 1px solid var(--rule-soft);
    border-radius: var(--radius);
    font-family: var(--font-mono);
    font-size: var(--text-xs);
    line-height: 1.7;
    color: var(--ink-2);
    white-space: pre-wrap;
    word-break: break-all;
}
</style>
