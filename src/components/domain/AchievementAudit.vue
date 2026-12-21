<script setup>
// @author skye17
// 教科研成果审核（人事端 / 校级兜底共用）
// 权限全部来自后端下发的权限点：achievement:read 决定数据范围（ALL 全校 / DEPT 本部门），
// achievement:audit 决定是否出现「通过 / 驳回」按钮（部门管理者没有该权限）
import { computed, onMounted, ref, watch } from 'vue'
import AppTag from '@/components/ui/AppTag.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppModal from '@/components/ui/AppModal.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import RejectModal from '@/components/domain/RejectModal.vue'
import { listAchievements, auditAchievement, rejectAchievement, listFiles, fileDownloadUrl } from '@/api/achievement'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { auditType, auditByText, formatTime } from '@/utils/format'
import { downloadCsv } from '@/utils/csv'

defineProps({
    embedded: { type: Boolean, default: false }
})

const auth = useAuthStore()
const ui = useUiStore()

// 全校视角（人事 / 校级）才显示部门列并可跨部门筛选
const scopeAll = computed(() => auth.scopeOf('achievement:read') === 'ALL')
const canAudit = computed(() => auth.can('achievement:audit'))
const categories = ['教学成果', '科研成果', '教研成果']
const statusFilter = ref('')
const categoryFilter = ref('')
const list = ref([])
const loading = ref(false)
const savingId = ref(null)

const rejectOpen = ref(false)
const rejectTarget = ref(null)

const fileOpen = ref(false)
const fileTitle = ref('')
const fileList = ref([])
const fileLoading = ref(false)

async function load() {
    loading.value = true
    try {
        list.value = await listAchievements({
            operatorId: auth.user?.userId,
            dept: scopeAll.value ? undefined : auth.user?.dept,
            status: statusFilter.value,
            category: categoryFilter.value
        })
    } catch (e) {
        ui.error(e.message)
        list.value = []
    } finally {
        loading.value = false
    }
}
onMounted(load)
watch([statusFilter, categoryFilter], load)

const pendingCount = computed(() => list.value.filter(a => a.status === '待审核').length)

async function approve(row) {
    const ok = await ui.confirm({
        title: '审核通过',
        description: `确认通过「${row.teacherName || row.empNo}」的成果「${row.title}」？通过后教师将无法再修改。`,
        confirmText: '通过'
    })
    if (!ok) return
    savingId.value = row.id
    try {
        await auditAchievement(row.id, auth.user.userId)
        ui.success('已通过审核')
        await load()
    } catch (e) {
        ui.error(e.message)
    } finally {
        savingId.value = null
    }
}

function openReject(row) {
    rejectTarget.value = row
    rejectOpen.value = true
}

async function doReject(reason) {
    const row = rejectTarget.value
    savingId.value = row.id
    try {
        await rejectAchievement(row.id, reason)
        ui.success('已驳回，教师可修改后重新提交')
        rejectOpen.value = false
        await load()
    } catch (e) {
        ui.error(e.message)
    } finally {
        savingId.value = null
    }
}

async function openFiles(row) {
    fileOpen.value = true
    fileTitle.value = `「${row.title}」的证明材料`
    fileList.value = []
    fileLoading.value = true
    try {
        fileList.value = await listFiles(row.id, auth.user?.userId)
    } catch (e) {
        ui.error(e.message)
    } finally {
        fileLoading.value = false
    }
}

function exportCsv() {
    if (!list.value.length) {
        ui.warn('当前筛选下没有可导出的数据')
        return
    }
    const header = scopeAll.value
        ? ['工号', '教师', '部门', '类别', '分类', '细分', '成果名称', '获得时间', '状态', '资料数']
        : ['工号', '教师', '类别', '分类', '细分', '成果名称', '获得时间', '状态', '资料数']
    const rows = list.value.map(a => {
        const base = [a.empNo, a.teacherName, a.category, a.type, a.subType, a.title, a.achieveDate, a.status, a.fileCount ?? 0]
        if (scopeAll.value) base.splice(2, 0, a.dept)
        return base
    })
    downloadCsv(`${scopeAll.value ? '全校' : auth.user?.dept || '本部门'}教科研成果`, header, rows)
}
</script>

<template>
  <div class="card">
    <div class="filter">
      <select
        v-model="statusFilter"
        class="select"
      >
        <option value="">
          全部状态
        </option>
        <option value="待审核">
          待审核
        </option>
        <option value="已审核">
          已审核
        </option>
        <option value="已驳回">
          已驳回
        </option>
      </select>
      <select
        v-model="categoryFilter"
        class="select"
      >
        <option value="">
          全部类别
        </option>
        <option
          v-for="c in categories"
          :key="c"
          :value="c"
        >
          {{ c }}
        </option>
      </select>
      <span class="hint">共 {{ list.length }} 条 · 待审核 {{ pendingCount }} 条</span>
      <span class="toolbar__spacer"></span>
      <AppButton
        variant="outline"
        size="sm"
        @click="exportCsv"
      >
        导出 CSV
      </AppButton>
    </div>

    <LoadingBlock
      v-if="loading"
      :rows="5"
    />
    <EmptyState
      v-else-if="!list.length"
      title="暂无成果记录"
      hint="教师提交成果后会出现在这里"
    />

    <div
      v-else
      class="table-wrap"
    >
      <table class="data-table">
        <thead>
          <tr>
            <th>教师</th>
            <th v-if="scopeAll">
              部门
            </th>
            <th>分类</th>
            <th>成果名称</th>
            <th>获得时间</th>
            <th>资料</th>
            <th>状态</th>
            <th>审核人</th>
            <th style="text-align: right">
              操作
            </th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="row in list"
            :key="row.id"
          >
            <td>
              <div class="is-strong">
                {{ row.teacherName || '-' }}
              </div>
              <div class="hint mono">
                {{ row.empNo }}
              </div>
            </td>
            <td v-if="scopeAll">
              {{ row.dept || '-' }}
            </td>
            <td>
              <div>{{ row.category }}</div>
              <div class="hint">
                {{ row.type }}<template v-if="row.subType">
                  · {{ row.subType }}
                </template>
              </div>
            </td>
            <td>
              <div class="is-strong">
                {{ row.title }}
              </div>
              <div
                v-if="row.content"
                class="hint"
                style="max-width: 260px"
              >
                {{ row.content }}
              </div>
            </td>
            <td class="mono">
              {{ row.achieveDate || '-' }}
            </td>
            <td>
              <button
                class="link-btn"
                @click="openFiles(row)"
              >
                {{ row.fileCount ?? 0 }} 份
              </button>
            </td>
            <td>
              <AppTag
                :type="auditType(row.status)"
                :text="row.status"
              />
              <div
                v-if="row.status === '已驳回' && row.auditRemark"
                class="hint mt-1"
                style="color: var(--danger); max-width: 180px"
              >
                {{ row.auditRemark }}
              </div>
            </td>
            <td>
              <div>{{ auditByText(row) }}</div>
              <div
                v-if="row.auditTime"
                class="hint mono"
              >
                {{ formatTime(row.auditTime) }}
              </div>
            </td>
            <td>
              <div
                v-if="canAudit && row.status === '待审核'"
                class="row-actions"
                style="justify-content: flex-end"
              >
                <button
                  class="link-btn"
                  :disabled="savingId === row.id"
                  @click="approve(row)"
                >
                  通过
                </button>
                <button
                  class="link-btn link-btn--danger"
                  :disabled="savingId === row.id"
                  @click="openReject(row)"
                >
                  驳回
                </button>
              </div>
              <span
                v-else
                class="hint"
              >—</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <RejectModal
    v-model:open="rejectOpen"
    :sub="rejectTarget ? `${rejectTarget.teacherName} · ${rejectTarget.title}` : ''"
    @confirm="doReject"
  />

  <AppModal
    v-model:open="fileOpen"
    :title="fileTitle"
    width="520px"
  >
    <LoadingBlock
      v-if="fileLoading"
      :rows="3"
    />
    <EmptyState
      v-else-if="!fileList.length"
      title="暂无证明材料"
    />
    <div
      v-else
      class="space-y-2"
    >
      <div
        v-for="f in fileList"
        :key="f.id"
        class="flex items-center justify-between"
        style="padding: 8px 12px; background: var(--surface-tint); border-radius: var(--radius)"
      >
        <a
          :href="fileDownloadUrl(f.id)"
          target="_blank"
          class="link-btn"
        >{{ f.fileName }}</a>
        <span class="hint">{{ Math.round((f.fileSize || 0) / 1024) }} KB</span>
      </div>
    </div>
  </AppModal>
</template>
