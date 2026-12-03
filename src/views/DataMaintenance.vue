<script setup>
// @author skye17
// 数据维护（校级 / 部门管理者共用）
// 三个页签：培训记录 / 年度学时目标 / 手工评分
// 权限：校级维护全校；部门管理者只能维护本部门教师（后端 AccessGuard 兜底校验）
// 修改数据后后端会清理 training / score / deptStats 缓存，画像与看板立即生效
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { store } from '../store.js'
import { listTeachers } from '../api/teacher.js'
import {
    listTrainingRecords, addTraining, updateTraining, deleteTraining
} from '../api/training.js'
import {
    listHourTargets, addHourTarget, updateHourTarget, deleteHourTarget
} from '../api/hourTarget.js'
import { listScores, saveManualScore, updateManualScore, deleteManualScore } from '../api/score.js'

const tabs = [
    { key: 'training', name: '培训记录' },
    { key: 'target', name: '年度学时目标' },
    { key: 'score', name: '评分录入' }
]
const activeTab = ref('training')

const categories = ['师德师风', '教学能力', '企业实践', '教研科研', '其他']
const trainTypes = ['培训', '课程', '实践']
const trainStatuses = ['已完成', '进行中']
const dimensions = ['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风']
const manualDims = ['教学实绩', '科研产出', '教研发展', '专业成长']

// ---------- 教师选择 ----------
const teachers = ref([])
const selectedEmpNo = ref('')
const keyword = ref('')
const teacherLoading = ref(false)

async function loadTeachers() {
    teacherLoading.value = true
    try {
        const data = await listTeachers({
            pageNum: 1,
            pageSize: 100,
            keyword: keyword.value || undefined
        })
        teachers.value = data.records || []
        // 当前选中的教师不在结果里时，默认选第一个
        if (teachers.value.length && !teachers.value.some(t => t.empNo === selectedEmpNo.value)) {
            selectedEmpNo.value = teachers.value[0].empNo
        }
    } catch (e) {
        alert(e.message)
    } finally {
        teacherLoading.value = false
    }
}

const currentTeacher = computed(() => teachers.value.find(t => t.empNo === selectedEmpNo.value) || null)

// ---------- 培训记录 ----------
const trainings = ref([])
const trainingLoading = ref(false)
const trainingModal = ref(false)
const trainingMode = ref('add') // add / edit
const editingTrainingId = ref(null)
const trainingSaving = ref(false)
const trainingForm = reactive({
    title: '', category: '教学能力', trainType: '培训', trainDate: '',
    hours: 0, credit: 0, status: '已完成'
})

async function loadTrainings() {
    if (!selectedEmpNo.value) return
    trainingLoading.value = true
    try {
        trainings.value = await listTrainingRecords(selectedEmpNo.value)
    } catch (e) {
        alert(e.message)
    } finally {
        trainingLoading.value = false
    }
}

function openTrainingAdd() {
    trainingMode.value = 'add'
    editingTrainingId.value = null
    Object.assign(trainingForm, {
        title: '', category: '教学能力', trainType: '培训',
        trainDate: new Date().toISOString().slice(0, 10),
        hours: 0, credit: 0, status: '已完成'
    })
    trainingModal.value = true
}

function openTrainingEdit(row) {
    trainingMode.value = 'edit'
    editingTrainingId.value = row.id
    Object.assign(trainingForm, {
        title: row.title, category: row.category, trainType: row.trainType,
        trainDate: row.trainDate, hours: Number(row.hours), credit: Number(row.credit),
        status: row.status
    })
    trainingModal.value = true
}

async function submitTraining() {
    if (!trainingForm.title.trim()) { alert('请填写培训名称'); return }
    if (!trainingForm.trainDate) { alert('请选择培训日期'); return }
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
        trainingModal.value = false
        await loadTrainings()
    } catch (e) {
        alert(e.message)
    } finally {
        trainingSaving.value = false
    }
}

async function removeTraining(row) {
    if (!confirm(`确定删除培训记录「${row.title}」吗？`)) return
    try {
        await deleteTraining(row.id)
        await loadTrainings()
    } catch (e) {
        alert(e.message)
    }
}

// ---------- 年度学时目标 ----------
const targetYear = ref(new Date().getFullYear())
const targets = ref([])
const targetLoading = ref(false)
const targetModal = ref(false)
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
        alert(e.message)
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
    targetModal.value = true
}

function openTargetEdit(row) {
    targetMode.value = 'edit'
    editingTargetId.value = row.id
    Object.assign(targetForm, {
        year: row.year, category: row.category, targetHours: Number(row.targetHours)
    })
    targetModal.value = true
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
        targetModal.value = false
        await loadTargets()
    } catch (e) {
        alert(e.message)
    } finally {
        targetSaving.value = false
    }
}

async function removeTarget(row) {
    if (!confirm(`确定删除 ${row.year} 年「${row.category}」目标吗？`)) return
    try {
        await deleteHourTarget(row.id)
        await loadTargets()
    } catch (e) {
        alert(e.message)
    }
}

// ---------- 手工评分 ----------
const period = ref('2025-2026-2')
const scoreRows = ref([])
const scoreLoading = ref(false)
const manualSaving = ref(false)
const manualForm = reactive({ dimName: '教学实绩', score: 0 })

async function loadScores() {
    if (!selectedEmpNo.value) return
    scoreLoading.value = true
    try {
        scoreRows.value = await listScores(selectedEmpNo.value, period.value)
    } catch (e) {
        alert(e.message)
    } finally {
        scoreLoading.value = false
    }
}

function scoreRow(dim) {
    return scoreRows.value.find(s => s.dimName === dim) || null
}

async function submitManual() {
    if (!period.value.trim()) { alert('请填写评价周期'); return }
    if (manualForm.score === null || manualForm.score === '' || manualForm.score < 0 || manualForm.score > 100) {
        alert('评分必须在 0~100 之间')
        return
    }
    manualSaving.value = true
    try {
        await saveManualScore({
            empNo: selectedEmpNo.value,
            dimName: manualForm.dimName,
            score: manualForm.score,
            period: period.value.trim()
        })
        await loadScores()
    } catch (e) {
        alert(e.message)
    } finally {
        manualSaving.value = false
    }
}

async function editManual(row) {
    const value = prompt(`修改「${row.dimName}」${row.period} 的手工评分（0~100）：`, row.score)
    if (value === null) return
    const num = Number(value)
    if (Number.isNaN(num) || num < 0 || num > 100) { alert('评分必须在 0~100 之间'); return }
    try {
        await updateManualScore(row.id, num)
        await loadScores()
    } catch (e) {
        alert(e.message)
    }
}

async function restoreManual(row) {
    if (!confirm(`恢复「${row.dimName}」为规则计算？当前手工评分将被清除`)) return
    try {
        await deleteManualScore(row.id)
        await loadScores()
    } catch (e) {
        alert(e.message)
    }
}

// ---------- 切换联动 ----------
async function loadAll() {
    await Promise.all([loadTrainings(), loadTargets(), loadScores()])
}

watch([selectedEmpNo, targetYear, period], loadAll)

onMounted(async () => {
    await loadTeachers()
    if (selectedEmpNo.value) await loadAll()
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">数据维护</h2>
        <p class="text-gray-500 text-sm mt-1">
            {{ store.currentUser?.role === 'admin' ? '维护全校教师的培训、学时目标与手工评分' : `维护本部门（${store.currentUser?.dept || ''}）教师的数据` }}
        </p>
    </div>

    <!-- 教师选择 -->
    <div class="card mb-4">
        <div class="flex flex-wrap items-center gap-3">
            <input v-model="keyword" placeholder="搜索姓名/工号" class="form-input w-48" @keyup.enter="loadTeachers">
            <button class="btn-outline text-sm" :disabled="teacherLoading" @click="loadTeachers">搜索教师</button>
            <span class="text-sm text-gray-500">当前教师：</span>
            <select v-model="selectedEmpNo" class="form-input w-72" :disabled="teachers.length === 0">
                <option v-if="teachers.length === 0" value="">暂无可维护教师</option>
                <option v-for="t in teachers" :key="t.empNo" :value="t.empNo">
                    {{ t.empNo }} {{ t.name }}（{{ t.dept || '未分配部门' }}）
                </option>
            </select>
            <span v-if="currentTeacher" class="text-xs text-gray-400">
                {{ currentTeacher.title || '暂无职称' }} · {{ currentTeacher.education || '暂无学历' }}
            </span>
        </div>
    </div>

    <!-- 页签 -->
    <div class="flex gap-1 border-b border-border-light mb-5">
        <button v-for="t in tabs" :key="t.key" type="button"
            class="px-4 py-2 text-sm font-medium border-b-2 -mb-px transition-colors"
            :class="activeTab === t.key
                ? 'border-primary text-primary'
                : 'border-transparent text-gray-500 hover:text-primary'"
            @click="activeTab = t.key">
            {{ t.name }}
        </button>
    </div>

    <!-- 培训记录 -->
    <div v-if="activeTab === 'training'" class="card">
        <div class="flex items-center justify-between mb-4">
            <span class="text-sm text-gray-500">共 {{ trainings.length }} 条培训记录</span>
            <button class="btn-primary text-sm" :disabled="!selectedEmpNo" @click="openTrainingAdd">+ 新增培训</button>
        </div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">培训名称</th>
                    <th class="table-th">学时分类</th>
                    <th class="table-th">参与形式</th>
                    <th class="table-th">日期</th>
                    <th class="table-th">学时/学分</th>
                    <th class="table-th">状态</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="trainingLoading">
                    <td colspan="7" class="table-td text-center text-gray-400 py-8">加载中...</td>
                </tr>
                <tr v-else-if="trainings.length === 0">
                    <td colspan="7" class="table-td text-center text-gray-400 py-8">暂无培训记录</td>
                </tr>
                <tr v-for="(r, idx) in trainings" :key="r.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-medium">{{ r.title }}</td>
                    <td class="table-td"><span class="tag bg-primary/10 text-primary">{{ r.category }}</span></td>
                    <td class="table-td text-gray-500">{{ r.trainType }}</td>
                    <td class="table-td text-gray-500">{{ r.trainDate }}</td>
                    <td class="table-td">{{ r.hours }} / {{ r.credit }}</td>
                    <td class="table-td">
                        <span class="tag" :class="r.status === '已完成' ? 'bg-success/10 text-success' : 'bg-accent/10 text-accent'">
                            {{ r.status }}
                        </span>
                    </td>
                    <td class="table-td">
                        <span class="text-primary text-sm cursor-pointer hover:text-accent mr-3" @click="openTrainingEdit(r)">编辑</span>
                        <span class="text-danger text-sm cursor-pointer hover:opacity-70" @click="removeTraining(r)">删除</span>
                    </td>
                </tr>
            </tbody>
        </table>
    </div>

    <!-- 年度学时目标 -->
    <div v-if="activeTab === 'target'" class="card">
        <div class="flex flex-wrap items-center gap-3 mb-4">
            <span class="text-sm text-gray-500">年度</span>
            <input v-model.number="targetYear" type="number" min="2000" max="2100" class="form-input w-28">
            <button class="btn-outline text-sm" @click="loadTargets">查询</button>
            <span class="flex-1"></span>
            <button class="btn-primary text-sm" :disabled="!selectedEmpNo" @click="openTargetAdd">+ 新增目标</button>
        </div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">年度</th>
                    <th class="table-th">学时分类</th>
                    <th class="table-th">目标学时</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="targetLoading">
                    <td colspan="4" class="table-td text-center text-gray-400 py-8">加载中...</td>
                </tr>
                <tr v-else-if="targets.length === 0">
                    <td colspan="4" class="table-td text-center text-gray-400 py-8">暂无学时目标</td>
                </tr>
                <tr v-for="(r, idx) in targets" :key="r.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td">{{ r.year }}</td>
                    <td class="table-td"><span class="tag bg-primary/10 text-primary">{{ r.category }}</span></td>
                    <td class="table-td font-medium text-primary">{{ r.targetHours }} 学时</td>
                    <td class="table-td">
                        <span class="text-primary text-sm cursor-pointer hover:text-accent mr-3" @click="openTargetEdit(r)">编辑</span>
                        <span class="text-danger text-sm cursor-pointer hover:opacity-70" @click="removeTarget(r)">删除</span>
                    </td>
                </tr>
            </tbody>
        </table>
    </div>

    <!-- 手工评分 -->
    <div v-if="activeTab === 'score'" class="card">
        <div class="flex flex-wrap items-center gap-3 mb-4">
            <span class="text-sm text-gray-500">评价周期</span>
            <input v-model="period" placeholder="如 2025-2026-2" class="form-input w-40" @keyup.enter="loadScores">
            <button class="btn-outline text-sm" :disabled="scoreLoading" @click="loadScores">加载</button>
            <span class="text-xs text-gray-400">师德师风由一票否决规则生成，不允许手工录入</span>
        </div>

        <table class="w-full mb-5">
            <thead>
                <tr>
                    <th class="table-th">维度</th>
                    <th class="table-th">当前得分</th>
                    <th class="table-th">来源</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="scoreLoading">
                    <td colspan="4" class="table-td text-center text-gray-400 py-6">加载中...</td>
                </tr>
                <tr v-for="dim in dimensions" :key="dim" class="table-row">
                    <td class="table-td font-medium">{{ dim }}</td>
                    <td class="table-td">{{ scoreRow(dim) ? scoreRow(dim).score : '-' }}</td>
                    <td class="table-td">
                        <span v-if="scoreRow(dim) && scoreRow(dim).manual === 1" class="tag bg-accent/10 text-accent">手工评分</span>
                        <span v-else-if="dim === '师德师风'" class="tag bg-primary/10 text-primary">一票否决</span>
                        <span v-else class="text-gray-400 text-sm">规则计算</span>
                    </td>
                    <td class="table-td">
                        <template v-if="scoreRow(dim) && scoreRow(dim).manual === 1">
                            <span class="text-primary text-sm cursor-pointer hover:text-accent mr-3" @click="editManual(scoreRow(dim))">改分</span>
                            <span class="text-danger text-sm cursor-pointer hover:opacity-70" @click="restoreManual(scoreRow(dim))">恢复规则</span>
                        </template>
                        <span v-else class="text-gray-300 text-sm">-</span>
                    </td>
                </tr>
            </tbody>
        </table>

        <div class="bg-bg-page rounded-md p-4">
            <div class="text-sm font-medium text-gray-700 mb-3">录入 / 覆盖手工评分</div>
            <div class="flex flex-wrap items-center gap-3">
                <select v-model="manualForm.dimName" class="form-input w-36">
                    <option v-for="d in manualDims" :key="d" :value="d">{{ d }}</option>
                </select>
                <input v-model.number="manualForm.score" type="number" min="0" max="100" step="0.1"
                    placeholder="0~100" class="form-input w-32">
                <button class="btn-primary text-sm" :disabled="manualSaving || !selectedEmpNo" @click="submitManual">
                    {{ manualSaving ? '保存中...' : '保存手工评分' }}
                </button>
            </div>
        </div>
    </div>

    <!-- 培训新增/编辑弹窗 -->
    <Transition name="modal">
        <div v-if="trainingModal" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[520px] p-6">
                <div class="text-lg font-bold text-primary mb-4">
                    {{ trainingMode === 'add' ? '新增培训记录' : '编辑培训记录' }}
                </div>
                <div class="grid grid-cols-2 gap-4">
                    <div class="col-span-2">
                        <label class="form-label">培训名称 *</label>
                        <input v-model="trainingForm.title" class="form-input" placeholder="如：教学能力提升培训">
                    </div>
                    <div>
                        <label class="form-label">学时分类</label>
                        <select v-model="trainingForm.category" class="form-input">
                            <option v-for="c in categories" :key="c" :value="c">{{ c }}</option>
                        </select>
                    </div>
                    <div>
                        <label class="form-label">参与形式</label>
                        <select v-model="trainingForm.trainType" class="form-input">
                            <option v-for="t in trainTypes" :key="t" :value="t">{{ t }}</option>
                        </select>
                    </div>
                    <div>
                        <label class="form-label">培训日期 *</label>
                        <input v-model="trainingForm.trainDate" type="date" class="form-input">
                    </div>
                    <div>
                        <label class="form-label">状态</label>
                        <select v-model="trainingForm.status" class="form-input">
                            <option v-for="s in trainStatuses" :key="s" :value="s">{{ s }}</option>
                        </select>
                    </div>
                    <div>
                        <label class="form-label">获得学时</label>
                        <input v-model.number="trainingForm.hours" type="number" min="0" step="0.5" class="form-input">
                    </div>
                    <div>
                        <label class="form-label">获得学分</label>
                        <input v-model.number="trainingForm.credit" type="number" min="0" step="0.1" class="form-input">
                    </div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" :disabled="trainingSaving" @click="trainingModal = false">取消</button>
                    <button class="btn-primary" :disabled="trainingSaving" @click="submitTraining">
                        {{ trainingSaving ? '保存中...' : '保存' }}
                    </button>
                </div>
            </div>
        </div>
    </Transition>

    <!-- 学时目标新增/编辑弹窗 -->
    <Transition name="modal">
        <div v-if="targetModal" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[420px] p-6">
                <div class="text-lg font-bold text-primary mb-4">
                    {{ targetMode === 'add' ? '新增学时目标' : '编辑学时目标' }}
                </div>
                <div class="space-y-4">
                    <div>
                        <label class="form-label">年度</label>
                        <input v-model.number="targetForm.year" type="number" min="2000" max="2100" class="form-input">
                    </div>
                    <div>
                        <label class="form-label">学时分类</label>
                        <select v-model="targetForm.category" class="form-input">
                            <option v-for="c in categories" :key="c" :value="c">{{ c }}</option>
                        </select>
                    </div>
                    <div>
                        <label class="form-label">目标学时</label>
                        <input v-model.number="targetForm.targetHours" type="number" min="0" step="0.5" class="form-input">
                    </div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" :disabled="targetSaving" @click="targetModal = false">取消</button>
                    <button class="btn-primary" :disabled="targetSaving" @click="submitTarget">
                        {{ targetSaving ? '保存中...' : '保存' }}
                    </button>
                </div>
            </div>
        </div>
    </Transition>
</template>
