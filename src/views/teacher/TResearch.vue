<script setup>
// @author skye17
// 教师端 - 教科研
// 三大类页签（教学成果 / 科研成果 / 教研成果），新增/编辑/查看由弹窗承载，PDF 资料随成果提交
import { computed, onMounted, reactive, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTabs from '@/components/ui/AppTabs.vue'
import AppTag from '@/components/ui/AppTag.vue'
import AppModal from '@/components/ui/AppModal.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import {
    listMyAchievements, addAchievement, updateAchievement, deleteAchievement,
    addFiles, deleteFile, listFiles, fileDownloadUrl
} from '@/api/achievement'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { auditType } from '@/utils/format'
import { downloadCsv } from '@/utils/csv'

defineOptions({ name: 'TeacherResearch' })

const auth = useAuthStore()
const ui = useUiStore()

// ---------- 分类体系（纯前端配置，后端同步校验） ----------
const categories = ['教学成果', '科研成果', '教研成果']
const typeOptions = ['课题', '论文', '专利', '竞赛', '精品课', '其他']
const topicSubTypes = ['校级课题', '区级课题', '市级课题', '省级课题', '国家级课题']
const compSubTypes = ['个人竞赛', '带学生竞赛']

const tabs = categories.map(c => ({ key: c, name: c }))
const activeCategory = ref('教学成果')
const list = ref([])
const loading = ref(false)

const ownEmpNo = computed(() => auth.empNo || '')
const rows = computed(() => list.value.filter(a => a.category === activeCategory.value))
const pendingCount = computed(() => rows.value.filter(a => a.status === '待审核').length)

// ---------- 弹窗表单（新增/编辑/查看共用） ----------
const modalOpen = ref(false)
const modalMode = ref('add') // add / edit / view
const editingId = ref(null)
const form = reactive({ type: '', subType: '', title: '', achieveDate: '', content: '' })
const saving = ref(false)

const existingFiles = ref([])
const newFiles = ref([])
const fileInput = ref(null)

const subTypeOptions = computed(() => (form.type === '课题' ? topicSubTypes : compSubTypes))
const needSubType = computed(() => form.type === '课题' || form.type === '竞赛')
const isView = computed(() => modalMode.value === 'view')
const modalTitle = computed(() => ({ add: '新增成果', edit: '编辑成果', view: '成果详情' }[modalMode.value] || '成果'))

async function load() {
    if (!ownEmpNo.value) return
    loading.value = true
    try {
        list.value = await listMyAchievements(ownEmpNo.value, auth.user?.userId)
    } catch (e) {
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}

function openAdd() {
    modalMode.value = 'add'
    editingId.value = null
    form.type = ''
    form.subType = ''
    form.title = ''
    form.achieveDate = ''
    form.content = ''
    existingFiles.value = []
    newFiles.value = []
    modalOpen.value = true
}

async function openForm(mode, a) {
    modalMode.value = mode
    editingId.value = a.id
    form.type = a.type
    form.subType = a.subType || ''
    form.title = a.title
    form.achieveDate = a.achieveDate || ''
    form.content = a.content || ''
    newFiles.value = []
    existingFiles.value = []
    modalOpen.value = true
    try {
        existingFiles.value = await listFiles(a.id, auth.user?.userId)
    } catch (e) {
        existingFiles.value = [] // 附件加载失败不阻塞编辑
    }
}

// 分类变化时细分联动：切到非课题/竞赛分类清空细分
function onTypeChange() {
    if (!needSubType.value) form.subType = ''
}

function onFileChange(e) {
    const picked = Array.from(e.target.files || [])
    picked.forEach(f => {
        if (!f.name.toLowerCase().endsWith('.pdf')) {
            ui.warn(`「${f.name}」不是 PDF 文件，仅支持 PDF 格式`)
            return
        }
        newFiles.value.push(f)
    })
    e.target.value = ''
}

function removeNewFile(i) {
    newFiles.value.splice(i, 1)
}

async function removeExistingFile(f) {
    const ok = await ui.confirm({
        title: '删除资料',
        description: `确定删除资料「${f.fileName}」吗？`,
        confirmText: '删除',
        danger: true
    })
    if (!ok) return
    try {
        await deleteFile(editingId.value, f.id, ownEmpNo.value)
        existingFiles.value = await listFiles(editingId.value, auth.user?.userId)
    } catch (e) {
        ui.error(e.message)
    }
}

async function save() {
    if (!form.type) { ui.warn('请选择成果分类'); return }
    if (needSubType.value && !form.subType) {
        ui.warn(form.type === '课题' ? '请选择课题级别' : '请选择竞赛类型')
        return
    }
    if (!form.title.trim()) { ui.warn('请填写成果名称'); return }
    if (modalMode.value === 'add' && newFiles.value.length === 0) { ui.warn('请上传至少一份 PDF 资料'); return }
    saving.value = true
    try {
        if (modalMode.value === 'add') {
            const fd = new FormData()
            fd.append('empNo', ownEmpNo.value)
            fd.append('category', activeCategory.value)
            fd.append('type', form.type)
            fd.append('subType', needSubType.value ? form.subType : '')
            fd.append('title', form.title.trim())
            fd.append('achieveDate', form.achieveDate)
            fd.append('content', form.content.trim())
            newFiles.value.forEach(f => fd.append('files', f))
            await addAchievement(fd)
            ui.success('成果已提交，等待审核')
        } else {
            await updateAchievement(editingId.value, {
                empNo: ownEmpNo.value,
                category: activeCategory.value,
                type: form.type,
                subType: needSubType.value ? form.subType : '',
                title: form.title.trim(),
                achieveDate: form.achieveDate,
                content: form.content.trim()
            })
            if (newFiles.value.length > 0) {
                const fd = new FormData()
                newFiles.value.forEach(f => fd.append('files', f))
                await addFiles(editingId.value, ownEmpNo.value, fd)
            }
            ui.success('成果已保存')
        }
        modalOpen.value = false
        await load()
    } catch (e) {
        ui.error(e.message)
    } finally {
        saving.value = false
    }
}

async function remove(a) {
    const ok = await ui.confirm({
        title: '删除成果',
        description: `确定删除成果「${a.title}」吗？删除后不可恢复。`,
        confirmText: '删除',
        danger: true
    })
    if (!ok) return
    try {
        await deleteAchievement(a.id, ownEmpNo.value)
        ui.success('成果已删除')
        await load()
    } catch (e) {
        ui.error(e.message)
    }
}

function download() {
    if (!rows.value.length) { ui.warn('暂无可导出的数据'); return }
    const header = ['类别', '分类', '细分', '成果名称', '内容', '获得时间', '状态', '资料数']
    const data = rows.value.map(a => [
        a.category, a.type, a.subType || '', a.title, a.content || '',
        a.achieveDate || '', a.status, a.fileCount ?? 0
    ])
    downloadCsv(`${activeCategory.value}成果`, header, data)
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="教科研"
      sub="填报个人教学、科研与教研成果，提交后由管理者审核"
    />

    <div class="card">
      <div class="card__body">
        <AppTabs
          v-model="activeCategory"
          :items="tabs"
        />

        <div class="toolbar mb-4">
          <span class="muted">
            共 <span
              class="mono"
              style="color: var(--navy)"
            >{{ rows.length }}</span> 条记录，待审核
            <span
              class="mono"
              style="color: var(--warn)"
            >{{ pendingCount }}</span> 条
          </span>
          <span class="toolbar__spacer"></span>
          <AppButton
            variant="outline"
            size="sm"
            :disabled="loading"
            @click="download"
          >
            导出
          </AppButton>
          <AppButton
            size="sm"
            @click="openAdd"
          >
            新增成果
          </AppButton>
        </div>

        <LoadingBlock
          v-if="loading"
          :rows="5"
        />

        <div
          v-else
          class="table-wrap"
        >
          <table class="data-table">
            <thead>
              <tr>
                <th>成果名称</th>
                <th>分类</th>
                <th>获得时间</th>
                <th>资料</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="rows.length === 0">
                <td colspan="6">
                  <EmptyState
                    title="暂无成果记录"
                    hint="点击右上角「新增成果」开始填报。"
                  />
                </td>
              </tr>
              <tr
                v-for="a in rows"
                :key="a.id"
              >
                <td>
                  <div class="is-strong">
                    {{ a.title }}
                  </div>
                  <div
                    v-if="a.content"
                    class="hint mt-0.5"
                  >
                    {{ a.content }}
                  </div>
                </td>
                <td>
                  <AppTag
                    type="navy"
                    :text="a.type"
                  />
                  <AppTag
                    v-if="a.subType"
                    type="muted"
                    :text="a.subType"
                    class="ml-1"
                  />
                </td>
                <td class="mono">
                  {{ a.achieveDate || '-' }}
                </td>
                <td>{{ a.fileCount ?? 0 }} 份</td>
                <td>
                  <AppTag
                    :type="auditType(a.status)"
                    :text="a.status"
                  />
                  <div
                    v-if="a.status === '已驳回' && a.auditRemark"
                    class="hint mt-1"
                    style="color: var(--danger)"
                  >
                    驳回原因：{{ a.auditRemark }}
                  </div>
                </td>
                <td>
                  <div class="row-actions">
                    <template v-if="a.status === '待审核' || a.status === '已驳回'">
                      <button
                        class="link-btn"
                        @click="openForm('edit', a)"
                      >
                        编辑
                      </button>
                      <button
                        class="link-btn link-btn--danger"
                        @click="remove(a)"
                      >
                        删除
                      </button>
                    </template>
                    <button
                      v-else
                      class="link-btn"
                      @click="openForm('view', a)"
                    >
                      查看
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <AppModal
      v-model:open="modalOpen"
      :title="modalTitle"
      :sub="activeCategory"
      width="580px"
    >
      <fieldset
        :disabled="isView"
        class="flex flex-col gap-4"
      >
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label class="field-label">分类 *</label>
            <select
              v-model="form.type"
              class="select"
              @change="onTypeChange"
            >
              <option
                value=""
                disabled
              >
                请选择分类
              </option>
              <option
                v-for="t in typeOptions"
                :key="t"
                :value="t"
              >
                {{ t }}
              </option>
            </select>
          </div>
          <div v-if="needSubType">
            <label class="field-label">{{ form.type === '课题' ? '课题级别' : '竞赛类型' }} *</label>
            <select
              v-model="form.subType"
              class="select"
            >
              <option
                value=""
                disabled
              >
                请选择
              </option>
              <option
                v-for="s in subTypeOptions"
                :key="s"
                :value="s"
              >
                {{ s }}
              </option>
            </select>
          </div>
        </div>

        <div>
          <label class="field-label">成果名称 *</label>
          <input
            v-model="form.title"
            class="input"
            placeholder="请输入成果名称"
          />
        </div>

        <div>
          <label class="field-label">获得时间</label>
          <input
            v-model="form.achieveDate"
            type="month"
            class="input"
          />
        </div>

        <div>
          <label class="field-label">成果内容（选填）</label>
          <textarea
            v-model="form.content"
            class="textarea"
            rows="3"
            placeholder="简要描述成果情况"
          ></textarea>
        </div>

        <div>
          <label class="field-label">成果资料（PDF）{{ isView ? '' : '· 新增时至少一份' }}</label>

          <div
            v-if="existingFiles.length"
            class="flex flex-col"
          >
            <div
              v-for="f in existingFiles"
              :key="f.id"
              class="flex items-center justify-between py-2"
              style="border-bottom: 1px solid var(--rule-soft)"
            >
              <a
                :href="fileDownloadUrl(f.id)"
                target="_blank"
                class="link-btn"
              >{{ f.fileName }}</a>
              <span class="flex items-center gap-3">
                <span class="hint">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
                <button
                  v-if="!isView"
                  type="button"
                  class="link-btn link-btn--danger"
                  @click="removeExistingFile(f)"
                >删除</button>
              </span>
            </div>
          </div>
          <div
            v-else-if="isView"
            class="hint"
          >
            暂无资料
          </div>

          <div
            v-if="newFiles.length"
            class="flex flex-col mt-2"
          >
            <div
              v-for="(f, i) in newFiles"
              :key="i"
              class="flex items-center justify-between py-2"
              style="border-bottom: 1px solid var(--rule-soft)"
            >
              <span>{{ f.name }}</span>
              <button
                type="button"
                class="link-btn link-btn--danger"
                @click="removeNewFile(i)"
              >
                移除
              </button>
            </div>
          </div>

          <div
            v-if="!isView"
            class="mt-3"
          >
            <input
              ref="fileInput"
              type="file"
              accept="application/pdf"
              multiple
              class="hidden"
              @change="onFileChange"
            />
            <AppButton
              variant="outline"
              size="sm"
              @click="fileInput && fileInput.click()"
            >
              选择 PDF 资料
            </AppButton>
            <span class="hint ml-2">仅支持 PDF，可多选</span>
          </div>
        </div>
      </fieldset>

      <template #footer>
        <AppButton
          variant="outline"
          @click="modalOpen = false"
        >
          {{ isView ? '关闭' : '取消' }}
        </AppButton>
        <AppButton
          v-if="!isView"
          :loading="saving"
          @click="save"
        >
          保存
        </AppButton>
      </template>
    </AppModal>
  </div>
</template>
