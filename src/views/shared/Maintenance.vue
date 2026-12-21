<script setup>
// @author skye17
// 数据维护（部门管理端 / 校级管理端共用）
// 三个页签：培训记录 / 年度学时目标 / 评分录入
// 权限：校级维护全校；部门管理者只能维护本部门教师（后端 AccessGuard 兜底校验）
// 修改后后端会清理 training / score / deptStats 缓存，画像与看板立即生效
defineOptions({ name: 'Maintenance' })

import { computed, onMounted, reactive, ref, watch } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppTabs from '@/components/ui/AppTabs.vue'
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import { listTeachers } from '@/api/teacher'
import { listTrainingRecords, addTraining, updateTraining, deleteTraining } from '@/api/training'
import { listHourTargets, addHourTarget, updateHourTarget, deleteHourTarget } from '@/api/hourTarget'
import { listScores, saveManualScore, updateManualScore, deleteManualScore } from '@/api/score'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { hourCategories, trainStatuses, trainTypes } from '@/data/constants'
import { dash } from '@/utils/format'

const auth = useAuthStore()
const ui = useUiStore()

const tabs = [
    { key: 'training', name: '培训记录' },
    { key: 'target', name: '年度学时目标' },
    { key: 'score', name: '评分录入' }
]
const activeTab = ref('training')

const dimensions = ['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风']
const manualDims = ['教学实绩', '科研产出', '教研发展', '专业成长']

const isAdmin = computed(() => auth.role === 'admin')
const scopeText = computed(() => (isAdmin.value
    ? '维护全校教师的培训记录、年度学时目标与手工评分'
    : `维护本部门（${auth.user?.dept || '-'}）教师的培训记录、年度学时目标与手工评分`))

// ---------- 教师选择 ----------
const teachers = ref([])
const selectedEmpNo = ref('')
const keyword = ref('')
const teacherLoading = ref(false)

async function loadTeachers() {
    teacherLoading.value = true
    try {
        const data = await listTeachers({ pageNum: 1, pageSize: 100, keyword: keyword.value || undefined })
        teachers.value = data.records || []
        // 当前选中的教师不在结果里时，默认选第一个
        if (teachers.value.length && !teachers.value.some(t => t.empNo === selectedEmpNo.value)) {
            selectedEmpNo.value = teachers.value[0].empNo
        }
    } catch (e) {
        ui.error(e.message)
        teachers.value = []
        selectedEmpNo.value = ''
    } finally {
        teacherLoading.value = false
    }
}

const currentTeacher = computed(() => teachers.value.find(t => t.empNo === selectedEmpNo.value) || null)

// ---------- 培训记录 ----------
const trainings = ref([])
const trainingLoading = ref(false)
const trainingOpen = ref(false)
const trainingMode = ref('add') // add / edit
const editingTrainingId = ref(null)
const trainingSaving = ref(false)
const trainingForm = reactive({
    title: '', category: '教学能力', trainType: '培训', trainDate: '', hours: 0, credit: 0, status: '已完成'
})

async function loadTrainings() {
    if (!selectedEmpNo.value) return
    trainingLoading.value = true
    try {
        trainings.value = await listTrainingRecords(selectedEmpNo.value)
    } catch (e) {
        ui.error(e.message)
        trainings.value = []
    } finally {
        trainingLoading.value = false
    }
}

function openTrainingAdd() {
    trainingMode.value = 'add'
    editingTrainingId.value = null
    Object.assign(trainingForm, {
        title: '',
        category: '教学能力',
        trainType: '培训',
        trainDate: new Date().toISOString().slice(0, 10),
        hours: 0,
        credit: 0,
        status: '已完成'
    })
    trainingOpen.value = true
}

function openTrainingEdit(row) {
    trainingMode.value = 'edit'
    editingTrainingId.value = row.id
    Object.assign(trainingForm, {
        title: row.title,
        category: row.category,
        trainType: row.trainType,
        trainDate: row.trainDate,
        hours: Number(row.hours),
        credit: Number(row.credit),
        status: row.status
    })
    trainingOpen.value = true
}

async function submitTraining() {
    if (!trainingForm.title.trim()) {
        ui.warn('请填写培训名称')
        return
    }
    if (!trainingForm.trainDate) {
        ui.warn('请选择培训日期')
        return
    }
    trainingSaving.value = true
    try {
        const data = {
            empNo: selectedEmpNo.value,
            title: trainingForm.title.trim(),
            category: trainingForm.category,
            trainType: trainingForm.trainType,
            trainDate: trainingForm.trainDate,
            hours: trainingForm.hours,
            credit: trainingForm.credit,
            status: trainingForm.status
        }
        if (trainingMode.value === 'add') await addTraining(data)
        else await updateTraining(editingTrainingId.value, data)
        trainingOpen.value = false
        ui.success(trainingMode.value === 'add' ? '培训记录已新增' : '培训记录已保存')
        await loadTrainings()
    } catch (e) {
        ui.error(e.message)
    } finally {
        trainingSaving.value = false
    }
}

async function removeTraining(row) {
    const ok = await ui.confirm({
        title: '删除培训记录',
        description: `确定删除培训记录「${row.title}」吗？删除后不可恢复。`,
        confirmText: '删除',
        danger: true
    })
    if (!ok) return
    try {
        await deleteTraining(row.id)
        ui.success('培训记录已删除')
        await loadTrainings()
    } catch (e) {
        ui.error(e.message)
    }
}

// ---------- 年度学时目标 ----------
const targetYear = ref(new Date().getFullYear())
const targets = ref([])
const targetLoading = ref(false)
const targetOpen = ref(false)
const targetMode = ref('add')
const editingTargetId = ref(null)
const targetSaving = ref(false)
const targetForm = reactive({ year: new Date().getFullYear(), category: '教学能力', targetHours: 0 })

async function loadTargets() {
    if (!selectedEmpNo.value) return
    targetLoading.value = true
    try {
        targets.value = await listHourTargets(selectedEmpNo.value, targetYear.value || undefined)
    } catch (e) {
        ui.error(e.message)
        targets.value = []
    } finally {
        targetLoading.value = false
    }
}

function openTargetAdd() {
    targetMode.value = 'add'
    editingTargetId.value = null
    Object.assign(targetForm, {
        year: targetYear.value || new Date().getFullYear(),
        category: '教学能力',
        targetHours: 0
    })
    targetOpen.value = true
}

function openTargetEdit(row) {
    targetMode.value = 'edit'
    editingTargetId.value = row.id
    Object.assign(targetForm, {
        year: row.year,
        category: row.category,
        targetHours: Number(row.targetHours)
    })
    targetOpen.value = true
}

async function submitTarget() {
    targetSaving.value = true
    try {
        const data = {
            empNo: selectedEmpNo.value,
            year: targetForm.year,
            category: targetForm.category,
            targetHours: targetForm.targetHours
        }
        if (targetMode.value === 'add') await addHourTarget(data)
        else await updateHourTarget(editingTargetId.value, data)
        targetOpen.value = false
        ui.success(targetMode.value === 'add' ? '学时目标已新增' : '学时目标已保存')
        await loadTargets()
    } catch (e) {
        ui.error(e.message)
    } finally {
        targetSaving.value = false
    }
}

async function removeTarget(row) {
    const ok = await ui.confirm({
        title: '删除学时目标',
        description: `确定删除 ${row.year} 年「${row.category}」目标吗？`,
        confirmText: '删除',
        danger: true
    })
    if (!ok) return
    try {
        await deleteHourTarget(row.id)
        ui.success('学时目标已删除')
        await loadTargets()
    } catch (e) {
        ui.error(e.message)
    }
}

// ---------- 评分录入 ----------
const period = ref('2025-2026-2')
const scoreRows = ref([])
const scoreLoading = ref(false)
const manualSaving = ref(false)
const manualForm = reactive({ dimName: '教学实绩', score: 0 })

const scoreEditOpen = ref(false)
const editingManual = ref(null)
const manualEditScore = ref(0)

async function loadScores() {
    if (!selectedEmpNo.value) return
    scoreLoading.value = true
    try {
        scoreRows.value = await listScores(selectedEmpNo.value, period.value)
    } catch (e) {
        ui.error(e.message)
        scoreRows.value = []
    } finally {
        scoreLoading.value = false
    }
}

function scoreRow(dim) {
    return scoreRows.value.find(s => s.dimName === dim) || null
}

async function submitManual() {
    if (!period.value.trim()) {
        ui.warn('请填写评价周期')
        return
    }
    const value = manualForm.score
    if (value === null || value === '' || Number.isNaN(Number(value)) || Number(value) < 0 || Number(value) > 100) {
        ui.warn('评分必须在 0~100 之间')
        return
    }
    manualSaving.value = true
    try {
        await saveManualScore({
            empNo: selectedEmpNo.value,
            dimName: manualForm.dimName,
            score: Number(value),
            period: period.value.trim()
        })
        ui.success('手工评分已保存')
        await loadScores()
    } catch (e) {
        ui.error(e.message)
    } finally {
        manualSaving.value = false
    }
}

// 改分：用弹窗代替原生 prompt
function openManualEdit(row) {
    editingManual.value = row
    manualEditScore.value = Number(row.score)
    scoreEditOpen.value = true
}

async function saveManualEdit() {
    const row = editingManual.value
    if (!row) return
    const num = Number(manualEditScore.value)
    if (Number.isNaN(num) || num < 0 || num > 100) {
        ui.warn('评分必须在 0~100 之间')
        return
    }
    manualSaving.value = true
    try {
        await updateManualScore(row.id, num)
        ui.success('手工评分已更新')
        scoreEditOpen.value = false
        await loadScores()
    } catch (e) {
        ui.error(e.message)
    } finally {
        manualSaving.value = false
    }
}

async function restoreManual(row) {
    const ok = await ui.confirm({
        title: '恢复规则计算',
        description: `恢复「${row.dimName}」为规则计算？当前手工评分将被清除。`,
        confirmText: '恢复',
        danger: true
    })
    if (!ok) return
    try {
        await deleteManualScore(row.id)
        ui.success('已恢复为规则计算')
        await loadScores()
    } catch (e) {
        ui.error(e.message)
    }
}

// ---------- 切换联动 ----------
async function loadAll() {
    await Promise.all([loadTrainings(), loadTargets(), loadScores()])
}

watch([selectedEmpNo, targetYear, period], loadAll)

// 首次进入：拉教师列表，选中变化后由 watch 触发三个页签的数据加载
onMounted(loadTeachers)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="数据维护"
      :sub="scopeText"
    >
      <template #actions>
        <AppTag
          :type="isAdmin ? 'navy' : 'muted'"
          :text="isAdmin ? '全校范围' : '本部门范围'"
        />
      </template>
    </PageHeader>

    <div class="sec-head">
      <span class="sec-no">01</span><span class="sec-head__text">维护对象</span>
    </div>

    <div
      class="card"
      style="margin-bottom: var(--gap-5)"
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
          @keyup.enter="loadTeachers"
        />
        <AppButton
          variant="outline"
          size="sm"
          :loading="teacherLoading"
          @click="loadTeachers"
        >
          搜索教师
        </AppButton>
        <span class="filter__field">当前教师</span>
        <select
          v-model="selectedEmpNo"
          class="select"
          :disabled="!teachers.length"
          style="min-width: 240px"
        >
          <option
            v-if="!teachers.length"
            value=""
          >
            暂无可维护教师
          </option>
          <option
            v-for="t in teachers"
            :key="t.empNo"
            :value="t.empNo"
          >
            {{ t.empNo }} {{ t.name }}（{{ t.dept || '未分配部门' }}）
          </option>
        </select>
        <span
          v-if="currentTeacher"
          class="hint"
        >
          {{ currentTeacher.title || '暂无职称' }} · {{ currentTeacher.education || '暂无学历' }}
        </span>
      </div>
    </div>

    <AppTabs
      v-model="activeTab"
      :items="tabs"
    />

    <!-- 培训记录 -->
    <div
      v-if="activeTab === 'training'"
      class="card"
    >
      <div class="card__head">
        <div class="card__title">
          培训记录
        </div>
        <div class="toolbar">
          <span class="card__hint">共 {{ trainings.length }} 条</span>
          <AppButton
            size="sm"
            :disabled="!selectedEmpNo"
            @click="openTrainingAdd"
          >
            新增培训
          </AppButton>
        </div>
      </div>

      <LoadingBlock
        v-if="trainingLoading"
        :rows="4"
      />
      <EmptyState
        v-else-if="!trainings.length"
        title="暂无培训记录"
        hint="选中教师后可补充其培训经历"
      />

      <div
        v-else
        class="table-wrap"
      >
        <table class="data-table">
          <thead>
            <tr>
              <th>培训名称</th>
              <th>学时分类</th>
              <th>参与形式</th>
              <th>日期</th>
              <th class="is-num">
                学时 / 学分
              </th>
              <th>状态</th>
              <th style="text-align: right">
                操作
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="r in trainings"
              :key="r.id"
            >
              <td class="is-strong">
                {{ r.title }}
              </td>
              <td>
                <AppTag
                  type="navy"
                  :text="r.category"
                />
              </td>
              <td>{{ r.trainType }}</td>
              <td class="mono">
                {{ r.trainDate }}
              </td>
              <td class="is-num mono">
                {{ r.hours }} / {{ r.credit }}
              </td>
              <td>
                <AppTag
                  :type="r.status === '已完成' ? 'ok' : 'warn'"
                  :text="r.status"
                />
              </td>
              <td>
                <div
                  class="row-actions"
                  style="justify-content: flex-end"
                >
                  <button
                    class="link-btn"
                    @click="openTrainingEdit(r)"
                  >
                    编辑
                  </button>
                  <button
                    class="link-btn link-btn--danger"
                    @click="removeTraining(r)"
                  >
                    删除
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- 年度学时目标 -->
    <div
      v-else-if="activeTab === 'target'"
      class="card"
    >
      <div class="filter">
        <span class="filter__field">年度</span>
        <input
          v-model.number="targetYear"
          type="number"
          min="2000"
          max="2100"
          class="input"
          style="width: 110px"
        />
        <AppButton
          variant="outline"
          size="sm"
          :loading="targetLoading"
          @click="loadTargets"
        >
          查询
        </AppButton>
        <span class="toolbar__spacer"></span>
        <AppButton
          size="sm"
          :disabled="!selectedEmpNo"
          @click="openTargetAdd"
        >
          新增目标
        </AppButton>
      </div>

      <LoadingBlock
        v-if="targetLoading"
        :rows="4"
      />
      <EmptyState
        v-else-if="!targets.length"
        title="暂无学时目标"
        hint="按年度与学时分类为教师设定目标学时"
      />

      <div
        v-else
        class="table-wrap"
      >
        <table class="data-table">
          <thead>
            <tr>
              <th>年度</th>
              <th>学时分类</th>
              <th class="is-num">
                目标学时
              </th>
              <th style="text-align: right">
                操作
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="r in targets"
              :key="r.id"
            >
              <td class="mono">
                {{ r.year }}
              </td>
              <td>
                <AppTag
                  type="navy"
                  :text="r.category"
                />
              </td>
              <td class="is-num is-strong">
                {{ dash(r.targetHours) }} 学时
              </td>
              <td>
                <div
                  class="row-actions"
                  style="justify-content: flex-end"
                >
                  <button
                    class="link-btn"
                    @click="openTargetEdit(r)"
                  >
                    编辑
                  </button>
                  <button
                    class="link-btn link-btn--danger"
                    @click="removeTarget(r)"
                  >
                    删除
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- 评分录入 -->
    <div
      v-else
      class="card"
    >
      <div class="filter">
        <span class="filter__field">评价周期</span>
        <input
          v-model="period"
          class="input"
          placeholder="如 2025-2026-2"
          style="width: 180px"
          @keyup.enter="loadScores"
        />
        <AppButton
          variant="outline"
          size="sm"
          :loading="scoreLoading"
          @click="loadScores"
        >
          加载
        </AppButton>
        <span class="hint">师德师风由一票否决规则生成，不允许手工录入</span>
      </div>

      <LoadingBlock
        v-if="scoreLoading"
        :rows="5"
      />

      <div
        v-else
        class="table-wrap"
      >
        <table class="data-table">
          <thead>
            <tr>
              <th>维度</th>
              <th class="is-num">
                当前得分
              </th>
              <th>来源</th>
              <th style="text-align: right">
                操作
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="dim in dimensions"
              :key="dim"
            >
              <td class="is-strong">
                {{ dim }}
              </td>
              <td class="is-num mono">
                {{ scoreRow(dim) ? dash(scoreRow(dim).score) : '-' }}
              </td>
              <td>
                <AppTag
                  v-if="scoreRow(dim) && scoreRow(dim).manual === 1"
                  type="warn"
                  text="手工评分"
                />
                <AppTag
                  v-else-if="dim === '师德师风'"
                  type="navy"
                  text="一票否决"
                />
                <span
                  v-else
                  class="hint"
                >规则计算</span>
              </td>
              <td>
                <div
                  v-if="scoreRow(dim) && scoreRow(dim).manual === 1"
                  class="row-actions"
                  style="justify-content: flex-end"
                >
                  <button
                    class="link-btn"
                    @click="openManualEdit(scoreRow(dim))"
                  >
                    改分
                  </button>
                  <button
                    class="link-btn link-btn--danger"
                    @click="restoreManual(scoreRow(dim))"
                  >
                    恢复规则
                  </button>
                </div>
                <span
                  v-else
                  class="hint"
                  style="display: block; text-align: right"
                >—</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="card__foot">
        <div class="sec-head">
          <span class="sec-no">02</span><span class="sec-head__text">录入 / 覆盖手工评分</span>
        </div>
        <div class="toolbar">
          <select
            v-model="manualForm.dimName"
            class="select"
            style="width: 150px"
          >
            <option
              v-for="d in manualDims"
              :key="d"
              :value="d"
            >
              {{ d }}
            </option>
          </select>
          <input
            v-model.number="manualForm.score"
            type="number"
            min="0"
            max="100"
            step="0.1"
            class="input"
            placeholder="0~100"
            style="width: 120px"
          />
          <AppButton
            size="sm"
            :loading="manualSaving"
            :disabled="!selectedEmpNo"
            @click="submitManual"
          >
            保存手工评分
          </AppButton>
        </div>
      </div>
    </div>

    <!-- 培训新增 / 编辑 -->
    <AppModal
      v-model:open="trainingOpen"
      :title="trainingMode === 'add' ? '新增培训记录' : '编辑培训记录'"
      :sub="currentTeacher ? `${currentTeacher.empNo} ${currentTeacher.name}` : ''"
      width="580px"
    >
      <div class="grid grid-cols-2 gap-4">
        <div class="col-span-2">
          <label class="field-label">培训名称 *</label>
          <input
            v-model="trainingForm.title"
            class="input"
            placeholder="如：教学能力提升培训"
          />
        </div>
        <div>
          <label class="field-label">学时分类</label>
          <select
            v-model="trainingForm.category"
            class="select"
          >
            <option
              v-for="c in hourCategories"
              :key="c"
              :value="c"
            >
              {{ c }}
            </option>
          </select>
        </div>
        <div>
          <label class="field-label">参与形式</label>
          <select
            v-model="trainingForm.trainType"
            class="select"
          >
            <option
              v-for="t in trainTypes"
              :key="t"
              :value="t"
            >
              {{ t }}
            </option>
          </select>
        </div>
        <div>
          <label class="field-label">培训日期 *</label>
          <input
            v-model="trainingForm.trainDate"
            type="date"
            class="input"
          />
        </div>
        <div>
          <label class="field-label">状态</label>
          <select
            v-model="trainingForm.status"
            class="select"
          >
            <option
              v-for="s in trainStatuses"
              :key="s"
              :value="s"
            >
              {{ s }}
            </option>
          </select>
        </div>
        <div>
          <label class="field-label">获得学时</label>
          <input
            v-model.number="trainingForm.hours"
            type="number"
            min="0"
            step="0.5"
            class="input"
          />
        </div>
        <div>
          <label class="field-label">获得学分</label>
          <input
            v-model.number="trainingForm.credit"
            type="number"
            min="0"
            step="0.1"
            class="input"
          />
        </div>
      </div>

      <template #footer>
        <AppButton
          variant="outline"
          :disabled="trainingSaving"
          @click="trainingOpen = false"
        >
          取消
        </AppButton>
        <AppButton
          :loading="trainingSaving"
          @click="submitTraining"
        >
          保存
        </AppButton>
      </template>
    </AppModal>

    <!-- 学时目标新增 / 编辑 -->
    <AppModal
      v-model:open="targetOpen"
      :title="targetMode === 'add' ? '新增学时目标' : '编辑学时目标'"
      :sub="currentTeacher ? `${currentTeacher.empNo} ${currentTeacher.name}` : ''"
      width="460px"
    >
      <div
        class="flex flex-col"
        style="gap: 16px"
      >
        <div>
          <label class="field-label">年度</label>
          <input
            v-model.number="targetForm.year"
            type="number"
            min="2000"
            max="2100"
            class="input"
          />
        </div>
        <div>
          <label class="field-label">学时分类</label>
          <select
            v-model="targetForm.category"
            class="select"
          >
            <option
              v-for="c in hourCategories"
              :key="c"
              :value="c"
            >
              {{ c }}
            </option>
          </select>
        </div>
        <div>
          <label class="field-label">目标学时</label>
          <input
            v-model.number="targetForm.targetHours"
            type="number"
            min="0"
            step="0.5"
            class="input"
          />
        </div>
      </div>

      <template #footer>
        <AppButton
          variant="outline"
          :disabled="targetSaving"
          @click="targetOpen = false"
        >
          取消
        </AppButton>
        <AppButton
          :loading="targetSaving"
          @click="submitTarget"
        >
          保存
        </AppButton>
      </template>
    </AppModal>

    <!-- 改分弹窗（替代原生 prompt） -->
    <AppModal
      v-model:open="scoreEditOpen"
      title="修改手工评分"
      :sub="editingManual ? `${editingManual.dimName} · ${editingManual.period}` : ''"
      width="420px"
    >
      <label class="field-label">评分（0~100）</label>
      <input
        v-model.number="manualEditScore"
        type="number"
        min="0"
        max="100"
        step="0.1"
        class="input"
      />

      <template #footer>
        <AppButton
          variant="outline"
          :disabled="manualSaving"
          @click="scoreEditOpen = false"
        >
          取消
        </AppButton>
        <AppButton
          :loading="manualSaving"
          @click="saveManualEdit"
        >
          保存
        </AppButton>
      </template>
    </AppModal>
  </div>
</template>
