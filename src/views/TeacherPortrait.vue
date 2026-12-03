<script setup>
// @author skye17
// 教师端 - 教师画像（参考外部系统「教师画像」页的版式：资料卡 + 页签 + 培训/学时内容区）
// 数据说明：
//   1. 顶部资料卡数据来自真实教师档案（t_teacher，经登录账号的 empNo 关联）
//   2. 五个能力维度来自 /api/dimensions（与全站看板共用同一份配置）
//   3. 培训/学时/计划任务来自 t_training、t_hour_target、t_plan_task，各页签共用培训画像聚合接口
import VChart from '../components/VChart.vue'
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { store } from '../store.js'
import { getTeacherByEmpNo, listTeachers } from '../api/teacher.js'
import { getDimensions } from '../api/meta.js'
import { chatTeacher } from '../api/ai.js'
import { listScores } from '../api/score.js'
import { getTrainingProfile } from '../api/training.js'
import { listPlanTasks, addPlanTask, updatePlanTask, deletePlanTask } from '../api/planTask.js'
import { listMyAchievements, listFiles, fileDownloadUrl } from '../api/achievement.js'
import {
    listMyEduRecords, addEduRecord, updateEduRecord, deleteEduRecord,
    addEduFiles, deleteEduFile, listEduFiles, eduFileDownloadUrl
} from '../api/eduRecord.js'
import { getMonthlyHours, importMonthlyHours, monthlyHoursTemplateUrl } from '../api/monthlyHours.js'

// ---------- 查看对象 ----------
// 三种使用场景：
//   1. 教师本人登录 → 只显示自己的档案
//   2. 校级管理端「个体画像抽查」点“查看详情” → 通过 emp-no 属性指定某位教师，弹窗中展示
//   3. 管理端独立进入本页（无 emp-no）→ 顶部下拉框自行选择教师
const props = defineProps({ empNo: { type: String, default: '' } })

const teacher = ref({})          // 当前查看的教师真实档案
const loading = ref(false)
const error = ref('')

const ownEmpNo = computed(() => (store.currentUser && store.currentUser.empNo) || '')
const isOwn = computed(() => !props.empNo && !!ownEmpNo.value)      // 未指定教师且账号绑定了档案 → 看自己
const showSelector = computed(() => !props.empNo && !ownEmpNo.value) // 只有在“未指定且无个人档案”时才需要下拉框

const teacherOptions = ref([])     // 管理者可选的教师列表（供下拉框）
const selectedEmpNo = ref('')      // 下拉框当前选中的工号

// 加载教师下拉列表（仅下拉选择场景需要；默认选中第一位教师）
// 后端单页上限 100 条，教师总数超过 100 时按页循环取全，避免下拉框漏人
async function loadOptions() {
    if (!showSelector.value) return
    try {
        const first = await listTeachers({ pageNum: 1, pageSize: 100 })
        let records = first.records || []
        const pages = first.pages || 1
        for (let p = 2; p <= pages; p++) {
            const next = await listTeachers({ pageNum: p, pageSize: 100 })
            records = records.concat(next.records || [])
        }
        teacherOptions.value = records
        if (!selectedEmpNo.value) selectedEmpNo.value = teacherOptions.value[0]?.empNo || ''
    } catch (e) {
        error.value = e.message
    }
}

// 按当前查看对象的工号拉取档案：指定教师 > 本人 > 下拉选择
async function load() {
    resetChat()                  // 切换查看对象时清空上一位的对话，避免串数据
    scoreList.value = []         // 先清空旧评分，避免切换教师瞬间显示上一个人的得分
    profile.value = null         // 同理，先清空培训数据，避免短暂显示上一位的学时
    planTasks.value = []
    achievements.value = []      // 清空旧教科研成果，避免切换教师瞬间显示上一位的数据
    eduRecords.value = []        // 清空旧继续教育上报记录
    monthlyHours.value = null    // 清空旧课时汇总
    editingId.value = null       // 切换对象时退出任务编辑态，避免残留编辑行
    profileError.value = ''
    const empNo = props.empNo || ownEmpNo.value || selectedEmpNo.value
    if (!empNo) { teacher.value = {}; return }
    loading.value = true
    error.value = ''
    try {
        teacher.value = await getTeacherByEmpNo(empNo)
        // 评分、培训、任务三个接口用 allSettled 并行请求：
        // 任何一个异常都不影响其它模块展示，只把失败的那块留空并给出提示
        const [scoreRes, profileRes, taskRes, achRes, eduRes, monthRes] = await Promise.allSettled([
            listScores(empNo),
            getTrainingProfile(empNo),
            listPlanTasks(empNo),
            listMyAchievements(empNo, store.currentUser?.userId),
            listMyEduRecords(empNo, store.currentUser?.userId),
            getMonthlyHours(empNo, monthlyYear.value)
        ])
        scoreList.value = scoreRes.status === 'fulfilled' ? scoreRes.value : []
        profile.value = profileRes.status === 'fulfilled' ? profileRes.value : null
        planTasks.value = taskRes.status === 'fulfilled' ? taskRes.value : []
        achievements.value = achRes.status === 'fulfilled' ? achRes.value : []
        eduRecords.value = eduRes.status === 'fulfilled' ? eduRes.value : []
        monthlyHours.value = monthRes.status === 'fulfilled' ? monthRes.value : null
        if (profileRes.status === 'rejected' || taskRes.status === 'rejected') {
            profileError.value = '培训学时数据加载失败，相关页签暂时为空'
        }
    } catch (e) {
        error.value = e.message
        teacher.value = {}
    } finally {
        loading.value = false
    }
}

// ---------- 继续教育记录：教师手动上报 + 二级权限审核 ----------
// 不同学习平台无法自动同步，教师上传 PDF 凭证，部门管理者审核通过后计入继续教育学时
const eduRecords = ref([])
const canReport = computed(() => isOwn.value) // 仅教师本人可上报
const eduHourTypes = ['公共', '专业']
const eduModes = ['线上', '线下']

const eduModalOpen = ref(false)
const eduEditingId = ref(null)            // null = 新增
const eduEditingStatus = ref('')
const eduSaving = ref(false)
const eduForm = reactive({ content: '', platform: '', hours: '', hourType: '公共', mode: '线上' })
const eduExistingFiles = ref([])          // 编辑时的已有附件
const eduNewFiles = ref([])               // 新选择的 PDF
const eduFileInput = ref(null)

function openEduAdd() {
    eduEditingId.value = null
    eduEditingStatus.value = ''
    eduForm.content = ''
    eduForm.platform = ''
    eduForm.hours = ''
    eduForm.hourType = '公共'
    eduForm.mode = '线上'
    eduExistingFiles.value = []
    eduNewFiles.value = []
    eduModalOpen.value = true
}

async function openEduEdit(r) {
    eduEditingId.value = r.id
    eduEditingStatus.value = r.status
    eduForm.content = r.content
    eduForm.platform = r.platform
    eduForm.hours = r.hours
    eduForm.hourType = r.hourType
    eduForm.mode = r.mode
    eduNewFiles.value = []
    eduExistingFiles.value = []
    eduModalOpen.value = true
    try {
        eduExistingFiles.value = await listEduFiles(r.id, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    }
}

// 只接收 PDF：扩展名在前端先挡一层，后端还会做 %PDF 魔数校验
function onEduFileChange(e) {
    const picked = Array.from(e.target.files || [])
    const invalid = picked.filter(f => !f.name.toLowerCase().endsWith('.pdf'))
    if (invalid.length) alert('仅支持 PDF 格式证明材料：' + invalid.map(f => f.name).join('、'))
    eduNewFiles.value.push(...picked.filter(f => f.name.toLowerCase().endsWith('.pdf')))
    if (eduFileInput.value) eduFileInput.value.value = ''
}

function removeEduNewFile(i) {
    eduNewFiles.value.splice(i, 1)
}

async function removeEduExistingFile(f) {
    if (!confirm(`确定删除附件「${f.fileName}」吗？`)) return
    try {
        await deleteEduFile(eduEditingId.value, f.id, teacher.value.empNo)
        eduExistingFiles.value = eduExistingFiles.value.filter(x => x.id !== f.id)
    } catch (e) {
        alert(e.message)
    }
}

async function saveEdu() {
    if (!eduForm.content.trim()) { alert('请填写学习内容'); return }
    if (!eduForm.platform.trim()) { alert('请填写平台/单位/机构'); return }
    const hours = Number(eduForm.hours)
    if (!hours || hours <= 0) { alert('请填写大于 0 的学时'); return }
    if (!eduEditingId.value && eduNewFiles.value.length === 0) {
        alert('请上传至少一份 PDF 证明材料'); return
    }
    eduSaving.value = true
    try {
        if (!eduEditingId.value) {
            const fd = new FormData()
            fd.append('empNo', teacher.value.empNo)
            fd.append('content', eduForm.content.trim())
            fd.append('platform', eduForm.platform.trim())
            fd.append('hours', String(hours))
            fd.append('hourType', eduForm.hourType)
            fd.append('mode', eduForm.mode)
            eduNewFiles.value.forEach(f => fd.append('files', f))
            await addEduRecord(fd)
        } else {
            await updateEduRecord(eduEditingId.value, {
                empNo: teacher.value.empNo,
                content: eduForm.content.trim(),
                platform: eduForm.platform.trim(),
                hours,
                hourType: eduForm.hourType,
                mode: eduForm.mode
            })
            if (eduNewFiles.value.length) {
                const fd = new FormData()
                eduNewFiles.value.forEach(f => fd.append('files', f))
                await addEduFiles(eduEditingId.value, teacher.value.empNo, fd)
            }
        }
        eduModalOpen.value = false
        await load() // 重新加载：继续教育学时同步变化
    } catch (e) {
        alert(e.message)
    } finally {
        eduSaving.value = false
    }
}

async function removeEdu(r) {
    if (!confirm(`确定删除「${r.content}」这条上报记录吗？`)) return
    try {
        await deleteEduRecord(r.id, teacher.value.empNo)
        await load()
    } catch (e) {
        alert(e.message)
    }
}

// 继续教育资料查看弹窗
const eduFileOpen = ref(false)
const eduFileTitle = ref('')
const eduFileList = ref([])
const eduFileLoading = ref(false)
async function openEduFiles(r) {
    eduFileOpen.value = true
    eduFileTitle.value = `「${r.content}」的 PDF 证明材料`
    eduFileList.value = []
    eduFileLoading.value = true
    try {
        eduFileList.value = await listEduFiles(r.id, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    } finally {
        eduFileLoading.value = false
    }
}

// ---------- 资料卡六项信息（字段名与后端 Teacher 实体一致） ----------
const infoFields = computed(() => [
    { icon: '🏛️', label: '所属部门', value: teacher.value.dept },
    { icon: '🎖️', label: '政治面貌', value: teacher.value.political },
    { icon: '⏳', label: '教龄', value: teacher.value.teachYears ? teacher.value.teachYears + ' 年' : '' },
    { icon: '☎️', label: '联系电话', value: teacher.value.phone },
    { icon: '🎓', label: '最高学历', value: teacher.value.education },
    { icon: '📅', label: '参加工作时间', value: teacher.value.employDate }
])

// ---------- 页签 ----------
// key 决定内容区渲染哪一块，name 显示在页签栏
const tabs = [
    { key: 'training', name: '培训数据' },
    { key: 'track', name: '成长轨迹' },
    { key: 'hours', name: '课时汇总' },
    { key: 'portrait', name: '教师画像' },
    { key: 'achievement', name: '教科研成果' },
    { key: 'plan', name: '计划任务' },
    { key: 'ai', name: 'AI 智能点评' }
]
const activeTab = ref('training') // 默认落在「培训数据」，进入即为培训信息 + 近3年对比分析

// ---------- 培训 / 学时 / 计划任务（真实数据） ----------
// 培训类四个页签共用一次聚合请求，返回结构见后端 TrainingProfileDTO
const profile = ref(null)      // 培训画像：年份序列、概览、学时汇总、分类汇总、成长轨迹
const planTasks = ref([])      // 计划任务清单（后端按截止时间升序）
const achievements = ref([])   // 教科研成果清单（该教师填报的成果，含附件数 fileCount）

// ---------- 计划任务自助维护（仅教师本人查看自己档案时可编辑） ----------
const taskForm = reactive({ title: '', deadline: '', status: '未开始' }) // 新增任务表单
const taskSaving = ref(false)  // 提交中标记，防止连点

// 教师本人（未指定工号且账号绑定了档案）才显示编辑入口；管理端弹窗查看他人档案时只读
const canEditTask = computed(() => !props.empNo && !!ownEmpNo.value)

// 单独刷新任务清单（增删改成功后调用）
async function reloadTasks() {
    const empNo = teacher.value?.empNo
    if (!empNo) return
    planTasks.value = await listPlanTasks(empNo)
}

// 新增任务：名称/计划完成时间/状态 → 调后端 → 清空表单并刷新列表
async function handleAddTask() {
    if (!taskForm.title.trim()) { alert('请填写任务名称'); return }
    if (!taskForm.deadline) { alert('请选择计划完成时间'); return }
    taskSaving.value = true
    try {
        await addPlanTask({
            empNo: teacher.value.empNo,
            title: taskForm.title.trim(),
            deadline: taskForm.deadline,
            status: taskForm.status
        })
        taskForm.title = ''
        taskForm.deadline = ''
        taskForm.status = '未开始'
        await reloadTasks()
    } catch (e) {
        alert(e.message)
    } finally {
        taskSaving.value = false
    }
}

// ---------- 行内编辑：点击「编辑」把该行切换为可改表单，保存后写回后端 ----------
const editingId = ref(null)                       // 正在编辑的任务主键（null = 无编辑中的行）
const editForm = reactive({ title: '', deadline: '', status: '未开始' }) // 编辑中的临时表单
const editSaving = ref(false)

// 状态标签配色：未开始=灰、进行中=蓝、已完成=绿
function statusClass(status) {
    if (status === '已完成') return 'bg-success/10 text-success'
    if (status === '进行中') return 'bg-accent/10 text-accent'
    return 'bg-gray-100 text-gray-500'
}

// 进入编辑：把该行现有值复制到临时表单，同一时间只允许编辑一行
function startEdit(t) {
    editingId.value = t.id
    editForm.title = t.title
    editForm.deadline = t.deadline
    editForm.status = t.status
}

// 取消编辑：直接退出编辑态，不改任何数据
function cancelEdit() {
    editingId.value = null
}

// 保存编辑：校验必填 → 调后端更新 → 本地同步该行 → 退出编辑态
async function saveEdit(t) {
    if (!editForm.title.trim()) { alert('请填写任务名称'); return }
    if (!editForm.deadline) { alert('请选择计划完成时间'); return }
    editSaving.value = true
    try {
        await updatePlanTask(t.id, {
            empNo: teacher.value.empNo,
            title: editForm.title.trim(),
            deadline: editForm.deadline,
            status: editForm.status
        })
        t.title = editForm.title.trim() // 后端成功后本地同步，省一次刷新
        t.deadline = editForm.deadline
        t.status = editForm.status
        editingId.value = null
    } catch (e) {
        alert(e.message)
    } finally {
        editSaving.value = false
    }
}

// 删除任务：确认 → 调后端 → 刷新列表
async function handleDeleteTask(t) {
    if (!confirm(`确定删除任务「${t.title}」吗？`)) return
    try {
        await deletePlanTask(t.id, teacher.value.empNo)
        await reloadTasks()
    } catch (e) {
        alert(e.message)
    }
}
const profileError = ref('')   // 培训数据加载失败的提示（档案本身照常展示）

// 四个指标的名称/颜色是纯展示配置，数值取接口里的对应序列
const metricMeta = {
    hour: { name: '获得学时', color: '#003366', series: 'hourSeries' },
    credit: { name: '获得学分', color: '#FFB800', series: 'creditSeries' },
    train: { name: '完成培训', color: '#00B42A', series: 'trainSeries' },
    course: { name: '完成课程', color: '#1a4d80', series: 'courseSeries' }
}
const activeMetric = ref('hour') // 当前选中的指标（对应分段按钮）

// 横轴年份：只显示该教师有培训记录的年度
const trainingYears = computed(() => profile.value?.years || [])

// 左侧「培训概览」的三个数字
const trainingSummary = computed(() => {
    const s = profile.value?.summary
    if (!s) return []
    return [
        { label: '累计获得学时', value: s.totalHours + ' 学时' },
        { label: '参与培训项目', value: s.projectCount + ' 项' },
        { label: '培训完成率', value: s.completionRate + '%' }
    ]
})

// 继续教育学时（每年 90 学时；专业教师 30 公共 + 60 专业；1/7 月半年一查，低于 60 预警）
const continuing = computed(() => profile.value?.continuing || null)
// 继续教育进度条：公共学时必显示，专业教师额外显示专业学时
const continuingProgress = computed(() => {
    const c = continuing.value
    if (!c) return []
    const rows = [{ name: '公共学时', done: c.publicDone, target: c.publicTarget }]
    if (Number(c.majorTarget) > 0) {
        rows.push({ name: '专业学时', done: c.majorDone, target: c.majorTarget })
    }
    return rows
})

// 近3年对比分析柱状图：切换指标后 computed 自动重算
const trainingChartOption = computed(() => {
    const m = metricMeta[activeMetric.value]
    return {
        tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
        grid: { left: 44, right: 24, top: 24, bottom: 28 },
        xAxis: {
            type: 'category',
            data: trainingYears.value,
            axisLine: { lineStyle: { color: '#E5E6EB' } },
            axisLabel: { color: '#86909C', fontSize: 12 }
        },
        yAxis: {
            type: 'value',
            splitLine: { lineStyle: { color: '#F2F3F5' } },
            axisLabel: { color: '#86909C', fontSize: 12 }
        },
        series: [{
            name: m.name,
            type: 'bar',
            barWidth: 26,
            data: profile.value?.[m.series] || [],
            itemStyle: { color: m.color, borderRadius: [4, 4, 0, 0] },
            label: { show: true, position: 'top', color: '#4E5969', fontSize: 11 }
        }]
    }
})

// ---------- 成长轨迹 ----------
// 接口按日期倒序返回最近 4 条培训记录
const trackEvents = computed(() => profile.value?.timeline || [])

// ---------- 课时汇总（每月课时 + 年度预警 + Excel 导入） ----------
// 预警线：专任教师 200 课时 / 兼课教师 60 课时（后端按岗位大类给阈值）
const monthlyHours = ref(null)
const monthlyYear = ref(new Date().getFullYear())
const canImportHours = computed(() => ['admin', 'dept'].includes(store.currentUser?.role))
const monthlyFileInput = ref(null)
const monthlyImporting = ref(false)

const monthlyStats = computed(() => {
    const m = monthlyHours.value
    if (!m) return []
    return [
        { label: `年度累计课时（${m.year}）`, value: m.total, unit: '课时', color: 'text-primary' },
        { label: '预警线', value: m.threshold, unit: '课时', color: 'text-accent' },
        { label: '状态', value: m.warning ? '未达标' : '已达标', unit: '', color: m.warning ? 'text-danger' : 'text-success' },
        { label: '月均课时', value: m.monthAvg, unit: '课时', color: 'text-primary' }
    ]
})

// 每月课时柱状图
const monthlyChartOption = computed(() => {
    const months = monthlyHours.value?.months || []
    return {
        grid: { left: 40, right: 16, top: 20, bottom: 24 },
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: months.map(m => m.month + '月'), axisLabel: { fontSize: 10, color: '#86909C' } },
        yAxis: { type: 'value', name: '课时', axisLabel: { fontSize: 10, color: '#86909C' }, splitLine: { lineStyle: { color: '#F2F3F5' } } },
        series: [{
            type: 'bar',
            data: months.map(m => Number(m.hours)),
            barWidth: '55%',
            itemStyle: { color: '#003366', borderRadius: [3, 3, 0, 0] }
        }]
    }
})

function triggerMonthlyImport() {
    if (monthlyFileInput.value) monthlyFileInput.value.click()
}

// 月度明细里的"累计课时"：前 idx+1 个月求和
function cumulative(idx) {
    const months = monthlyHours.value?.months || []
    return months.slice(0, idx + 1).reduce((a, b) => a + Number(b.hours), 0).toFixed(1)
}

async function onMonthlyFileChange(e) {
    const file = (e.target.files || [])[0]
    if (!file) return
    if (!/\.(xlsx|xls)$/i.test(file.name)) {
        alert('仅支持 Excel 文件（.xlsx/.xls）')
        e.target.value = ''
        return
    }
    monthlyImporting.value = true
    try {
        const fd = new FormData()
        fd.append('file', file)
        const r = await importMonthlyHours(fd, store.currentUser?.userId, monthlyYear.value)
        alert(`导入成功：${r.teacherCount} 位教师，共 ${r.cellCount} 个月度课时`)
        await load()
    } catch (err) {
        alert(err.message)
    } finally {
        monthlyImporting.value = false
        e.target.value = ''
    }
}

// ---------- 学时汇总 ----------
// 四个统计卡；数值全部由后端按"年度目标 + 已完成记录"算好
const hourStats = computed(() => {
    const h = profile.value?.hours
    if (!h) return []
    return [
        { label: `年度目标学时（${h.year}）`, value: h.targetHours, unit: '学时', color: 'text-primary' },
        { label: '已完成学时', value: h.doneHours, unit: '学时', color: 'text-success' },
        { label: '完成率', value: h.completionRate, unit: '%', color: 'text-accent' },
        { label: '累计学时', value: h.totalHours, unit: '学时', color: 'text-primary' }
    ]
})
// 各培训类型的学时进度（用于进度条）：done = 已完成学时，target = 年度目标学时
const hourProgress = computed(() => profile.value?.hourProgress || [])

// ---------- 学时分类汇总 ----------
const categoryData = computed(() => profile.value?.categories || [])
const categoryChartOption = computed(() => ({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11, color: '#4E5969' } },
    series: [{
        type: 'pie',
        radius: ['45%', '68%'],
        center: ['50%', '44%'],
        itemStyle: { borderColor: '#fff', borderWidth: 2 },
        label: { fontSize: 11, color: '#4E5969' },
        data: categoryData.value
    }]
}))

// ---------- 五维能力（教师画像页签得分明细） ----------
const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
// 各维度得分来自后端评分表 t_score（GET /api/scores/emp-no/{工号}）
// scoreList 是接口返回的原始记录，scores 按 dimensions 的顺序对齐成数组供图表使用
// 某维度没有评分记录时记 0 分，页面会显示为"待评价"
const scoreList = ref([])
const scores = computed(() => dimensions.value.map(d => {
    const row = scoreList.value.find(s => s.dimName === d)
    return row ? Number(row.score) : 0
}))
// 是否已有该维度评分记录：用于区分"0 分（师德一票否决）"和"待评价"
const hasScore = computed(() => dimensions.value.map(d => scoreList.value.some(s => s.dimName === d)))

// 五维评分规则说明弹窗（规则详情与后端 ScoreRuleService 保持一致）
const ruleOpen = ref(false)
const scoreRules = [
    {
        dim: '教学实绩', base: 60,
        items: ['教学能力培训已完成学时 × 0.5（封顶 +25）', '已审核教学成果每项 +6（封顶 +15）', '持教师资格证 +5']
    },
    {
        dim: '科研产出', base: 62,
        items: ['已审核科研成果：课题15 / 专利12 / 论文10 / 竞赛10 / 精品课8 / 其他6', '级别系数：国家级1.6 / 省级1.4 / 市级1.2 / 区级1.1（封顶 +30）', '教研科研类培训已完成学时 × 0.3（封顶 +8）']
    },
    {
        dim: '教研发展', base: 62,
        items: ['已审核教研成果每项 +8（封顶 +28）', '教研科研类培训已完成学时 × 0.4（封顶 +10）']
    },
    {
        dim: '专业成长', base: 50,
        items: ['培训已完成学时 / 年度目标 72 学时 × 30（封顶 +30）', '学历：博士 +12 / 硕士 +8 / 本科 +4', '职称：教授 +15 / 副教授 +10 / 高级讲师 +8 / 讲师 +7 / 助理讲师 +4', '企业实践学时 × 0.15（封顶 +12）、计划任务完成率 × 10']
    },
    {
        dim: '师德师风', base: 100,
        items: ['达标项：无问题固定 100 分', '发生师德师风问题一律 0 分（一票否决）']
    }
]
const abilityTags = ['课堂教学优秀', '学生评价高', '师德师风良好', '科研产出待提升', '教研参与不足', '专业成长放缓']

// ---------- 教科研成果（该教师填报的成果，只读展示 + PDF 资料查看/下载） ----------
const achievementCounts = computed(() => ({
    total: achievements.value.length,
    audited: achievements.value.filter(a => a.status === '已审核').length,
    pending: achievements.value.filter(a => a.status === '待审核').length
}))

// 审核状态标签配色：待审核=橙黄、已审核=绿、已驳回=红（教科研成果与继续教育共用）
function achStatusClass(status) {
    if (status === '已审核') return 'bg-success/10 text-success'
    if (status === '已驳回') return 'bg-danger/10 text-danger'
    return 'bg-accent/10 text-accent'
}

// PDF 资料查看弹窗（教师画像页只读，仅提供查看/下载）
const achFileOpen = ref(false)
const achFiles = ref([])
const achFileTitle = ref('')
const achFileLoading = ref(false)

async function openAchFiles(a) {
    achFileOpen.value = true
    achFileTitle.value = `「${a.title}」的 PDF 资料`
    achFileLoading.value = true
    achFiles.value = []
    try {
        achFiles.value = await listFiles(a.id, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    } finally {
        achFileLoading.value = false
    }
}

// ---------- AI 智能点评（对话式）----------
// 每次提问都带上教师档案、五维得分和最近几轮对话，由后端生成回答
const chatMessages = ref([])   // 消息列表：[{ role:'user'|'assistant', content }]
const chatInput = ref('')      // 输入框内容
const chatting = ref(false)    // 是否正在等待后端回答
const typing = ref(false)      // 是否正在逐字打印回答（打印期间禁止再次发送）
const chatMode = ref('')       // rule=规则引擎 / llm=大模型
const chatBox = ref(null)      // 消息容器，用于新消息后自动滚到底部

// 打断标记：清空对话或切换教师时自增，正在打印的旧回答会立刻停下
let typeToken = 0

const quickQuestions = ['这位教师的优势和短板是什么？', '各项能力得分如何？', '请给出针对性的改进建议']

/**
 * 提问
 * @param {string} question 问题内容
 * @param {boolean} showUser 是否把问题显示成用户气泡（进入页签时的开场总结用 false）
 */
async function askAi(question, showUser = true) {
    if (chatting.value || typing.value || !question) return
    // 历史要在压入本次提问之前取，保证上下文只包含之前的轮次
    const history = chatMessages.value.map(m => ({ role: m.role, content: m.content }))
    if (showUser) chatMessages.value.push({ role: 'user', content: question })
    chatInput.value = ''
    chatting.value = true
    await nextTick()
    scrollChat()
    try {
        const res = await chatTeacher({
            empNo: teacher.value.empNo,
            name: teacher.value.name,
            dept: teacher.value.dept,
            title: teacher.value.title,
            teachYears: teacher.value.teachYears,
            dimensions: dimensions.value.map((d, i) => ({ name: d, score: scores.value[i] })),
            history,
            question
        })
        chatMode.value = res.mode
        // 先插入一条空回答，再逐字填充，形成"打字机"效果
        chatMessages.value.push({ role: 'assistant', content: '', typing: true })
        chatting.value = false          // 收到内容后收起"思考中"提示
        typing.value = true
        await typeOut(chatMessages.value[chatMessages.value.length - 1], res.answer)
    } catch (e) {
        chatting.value = false
        chatMessages.value.push({ role: 'assistant', content: '抱歉，点评服务暂不可用：' + e.message })
    } finally {
        chatting.value = false
        typing.value = false
        await nextTick()
        scrollChat()
    }
}

/**
 * 逐字打印回答
 * @param {object} message 消息对象（直接修改它的 content 触发界面更新）
 * @param {string} text 后端返回的完整回答
 */
async function typeOut(message, text) {
    const token = ++typeToken          // 记住本次打印的编号
    message.typing = true
    for (let i = 1; i <= text.length; i++) {
        if (token !== typeToken) return // 已被清空/切换教师打断，立即停止
        message.content = text.slice(0, i)
        scrollChat()
        await new Promise(r => setTimeout(r, 20)) // 每个字间隔 20 毫秒
    }
    message.typing = false
}

// 消息区滚动到底部，让最新一条始终可见
function scrollChat() {
    const el = chatBox.value
    if (el) el.scrollTop = el.scrollHeight
}

function resetChat() {
    typeToken++                 // 打断正在进行的逐字打印
    typing.value = false
    chatMessages.value = []
    chatMode.value = ''
    chatInput.value = ''
}

// 切到「AI 智能点评」页签时自动出一段开场总结（不显示用户气泡，避免"自己问自己"的观感）
watch(activeTab, t => {
    if (t === 'ai' && !chatMessages.value.length && !chatting.value) {
        askAi('请总结这位教师的能力表现', false)
    }
})

// 档案变更（如在"基本信息"页编辑保存后）自动重新拉取，保证资料卡不显示旧数据
watch(() => store.teacherListVersion, () => { loadOptions(); load() })

// 管理者切换下拉框中的教师时，重新拉取对应档案
watch(selectedEmpNo, load)
// 抽查弹窗切换到另一位教师时（emp-no 属性变化），重新拉取档案
watch(() => props.empNo, load)

onMounted(async () => {
    await loadOptions()   // 先准备教师下拉列表，确定默认查看对象
    load()
    try {
        dimensions.value = await getDimensions() // 维度来自后端，失败则保留默认值
    } catch (e) { /* 保留默认维度，页面仍可渲染 */ }
})
</script>

<template>
    <div class="mb-5 flex justify-between items-end">
        <div>
            <h2 class="text-xl font-bold text-primary">教师画像</h2>
            <p class="text-gray-500 text-sm mt-1">
                {{ isOwn ? '个人档案、培训学时与能力画像一屏掌握' : props.empNo ? '教师个体画像详情' : '全校教师档案、培训学时与能力画像查询' }}
            </p>
        </div>
        <!-- 管理者视角：选择要查看的教师（教师本人登录时隐藏，只能看自己） -->
        <div v-if="showSelector" class="flex items-center gap-2">
            <span class="text-sm text-gray-500">查看教师</span>
            <select v-model="selectedEmpNo"
                class="px-3 py-2 border border-border-light rounded-md text-sm w-64 focus:outline-none focus:border-primary">
                <option v-for="t in teacherOptions" :key="t.empNo" :value="t.empNo">
                    {{ t.empNo }} · {{ t.name }}（{{ t.dept }}）
                </option>
            </select>
        </div>
    </div>

    <!-- ========== 顶部资料卡：深蓝渐变横幅（头像 + 姓名 + 年龄/职称/工号）+ 白底六项信息 ========== -->
    <div class="bg-white rounded-lg border border-border-light overflow-hidden mb-5 animate-fade-up">
        <div class="relative bg-gradient-to-r from-primary to-primary-light px-6 py-6">
            <!-- 装饰圆：呼应登录页的漂浮元素，让横幅不至于单调 -->
            <div class="absolute -right-10 -top-16 w-52 h-52 rounded-full bg-white/10"></div>
            <div class="absolute right-24 bottom-0 w-24 h-24 rounded-full bg-white/5"></div>

            <div class="relative flex items-center gap-6">
                <!-- 头像占位：正式版可替换为教师本人照片 -->
                <div class="w-24 h-28 rounded-md bg-white/10 border-2 border-white/30 flex items-center justify-center text-white/60 text-xs">
                    暂无照片
                </div>
                <div class="text-white">
                    <div class="text-2xl font-bold">{{ teacher.name || '-' }}</div>
                    <div class="flex items-center gap-6 mt-3 text-sm text-white/80">
                        <span>年龄 {{ teacher.age ? teacher.age + ' 岁' : '-' }}</span>
                        <span>职称 {{ teacher.title || '-' }}</span>
                        <span>工号 {{ teacher.empNo || '-' }}</span>
                    </div>
                </div>
                <div class="ml-auto self-start">
                    <span class="tag bg-white/15 text-white">{{ teacher.employStatus || '在职' }}</span>
                </div>
            </div>
        </div>

        <!-- 六项信息：三列两行，与参考页的信息区一致 -->
        <div class="px-6 py-5 grid grid-cols-3 gap-x-8 gap-y-5">
            <div v-for="f in infoFields" :key="f.label">
                <div class="text-xs text-gray-400 mb-1">{{ f.icon }} {{ f.label }}</div>
                <div class="text-sm font-medium text-gray-800">{{ f.value || '无' }}</div>
            </div>
        </div>
    </div>

    <!-- ========== 页签栏：选中项主色文字 + 底部短横线 ========== -->
    <div class="bg-white rounded-lg border border-border-light mb-5 px-3 flex items-center gap-1 overflow-x-auto">
        <button v-for="tab in tabs" :key="tab.key"
            class="relative px-4 py-3 text-sm whitespace-nowrap transition-colors"
            :class="activeTab === tab.key ? 'text-primary font-medium' : 'text-gray-600 hover:text-accent'"
            @click="activeTab = tab.key">
            {{ tab.name }}
            <span v-if="activeTab === tab.key"
                class="absolute left-4 right-4 bottom-0 h-0.5 rounded-full bg-primary animate-tab-line"></span>
        </button>
    </div>

    <!-- ========== 内容区（按页签切换） ========== -->
    <div v-if="profileError" class="card text-sm text-gray-500 mb-4">{{ profileError }}</div>
    <div v-if="loading" class="card text-center text-gray-400 py-10 text-sm">加载中...</div>

    <!-- 培训数据：左侧培训概览 + 右侧近3年对比分析 -->
    <div v-else-if="activeTab === 'training'" class="card animate-fade-up">
        <div class="flex justify-between items-center mb-4">
            <div class="form-group-title mb-0">培训信息</div>
            <span class="text-xs text-gray-400 cursor-pointer hover:text-accent">详情 ›</span>
        </div>

        <!-- 继续教育学时：每年 90 学时，专业教师 30 公共 + 60 专业，1/7 月半年一查 -->
        <div v-if="continuing" class="mb-5 rounded-lg bg-bg-page p-4">
            <div class="flex items-center justify-between flex-wrap gap-2 mb-3">
                <div class="flex items-center gap-2">
                    <span class="font-medium text-gray-800">继续教育学时</span>
                    <span class="tag bg-primary/10 text-primary">{{ continuing.teacherType }}</span>
                    <span class="tag bg-gray-100 text-gray-600">{{ continuing.year }} 年度</span>
                </div>
                <span class="text-sm text-gray-600">
                    年度目标 <b class="text-primary">{{ continuing.totalTarget }}</b> 学时 ·
                    已完成 <b :class="continuing.warning ? 'text-danger' : 'text-success'">{{ continuing.totalDone }}</b> 学时
                    （{{ continuing.completionRate }}%）
                </span>
            </div>
            <div class="space-y-3">
                <div v-for="p in continuingProgress" :key="p.name">
                    <div class="flex justify-between text-sm mb-1">
                        <span class="text-gray-700">{{ p.name }}</span>
                        <span class="text-gray-500">{{ p.done }} / {{ p.target }} 学时</span>
                    </div>
                    <div class="h-2 rounded-full bg-white overflow-hidden">
                        <div class="h-full rounded-full transition-all"
                            :class="continuing.warning ? 'bg-warning' : 'bg-primary'"
                            :style="{ width: (p.target ? Math.min(p.done / p.target * 100, 100) : 0) + '%' }"></div>
                    </div>
                </div>
            </div>
            <div class="mt-3 text-sm font-medium" :class="continuing.warning ? 'text-danger' : 'text-success'">
                {{ continuing.warning ? '⚠️ ' : '✅ ' }}{{ continuing.warningText }}
            </div>
            <div class="text-xs text-gray-400 mt-1">
                检查点：每年 1 月、7 月；当年累计学时低于 {{ continuing.checkThreshold }} 学时触发预警
            </div>
        </div>

        <!-- 继续教育上报记录：不同学习平台无法自动同步，教师手动上传 PDF 凭证，二级权限审核后计入 -->
        <div class="mb-5">
            <div class="flex items-center justify-between mb-2">
                <div class="text-sm font-medium text-gray-700">
                    继续教育记录
                    <span class="text-xs text-gray-400 ml-1">（学习平台不统一，需手动上报；审核通过后计入继续教育学时）</span>
                </div>
                <button v-if="canReport" class="btn-primary !py-1 !px-3 text-xs" @click="openEduAdd">+ 上报记录</button>
            </div>
            <table class="w-full">
                <thead>
                    <tr>
                        <th class="table-th">内容</th>
                        <th class="table-th">平台/单位/机构</th>
                        <th class="table-th">学时</th>
                        <th class="table-th">专业/公共</th>
                        <th class="table-th">线上/线下</th>
                        <th class="table-th">资料</th>
                        <th class="table-th">状态</th>
                        <th v-if="canReport" class="table-th">操作</th>
                    </tr>
                </thead>
                <tbody>
                    <tr v-if="eduRecords.length === 0">
                        <td :colspan="canReport ? 8 : 7" class="table-td text-center text-gray-400 py-6">
                            暂无上报记录{{ canReport ? '，点击右上角「+ 上报记录」提交学习凭证' : '' }}
                        </td>
                    </tr>
                    <tr v-for="r in eduRecords" :key="r.id" class="table-row">
                        <td class="table-td">{{ r.content }}</td>
                        <td class="table-td text-gray-500">{{ r.platform }}</td>
                        <td class="table-td font-medium text-primary">{{ r.hours }} 学时</td>
                        <td class="table-td"><span class="tag bg-primary/10 text-primary">{{ r.hourType }}</span></td>
                        <td class="table-td text-gray-500">{{ r.mode }}</td>
                        <td class="table-td">
                            <span class="text-primary text-sm cursor-pointer hover:opacity-70"
                                @click="openEduFiles(r)">{{ r.fileCount ?? 0 }} 份</span>
                        </td>
                        <td class="table-td">
                            <span class="tag" :class="achStatusClass(r.status)">{{ r.status }}</span>
                            <div v-if="r.status === '已驳回' && r.auditRemark" class="text-xs text-danger mt-1 max-w-48">
                                原因：{{ r.auditRemark }}
                            </div>
                        </td>
                        <td v-if="canReport" class="table-td">
                            <template v-if="r.status === '待审核' || r.status === '已驳回'">
                                <span class="text-primary text-sm cursor-pointer hover:text-accent mr-3" @click="openEduEdit(r)">编辑</span>
                                <span class="text-red-500 text-sm cursor-pointer hover:text-red-600" @click="removeEdu(r)">删除</span>
                            </template>
                            <span v-else class="text-gray-300 text-sm">-</span>
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>

        <div class="grid grid-cols-[300px_1fr] gap-6">
            <!-- 左：培训概览（替代参考页的插画位，展示更有用的数字） -->
            <div class="relative overflow-hidden rounded-lg bg-gradient-to-br from-primary/5 to-primary/10 p-5 flex flex-col justify-between">
                <div class="absolute -right-8 -bottom-10 w-32 h-32 rounded-full bg-white/40"></div>
                <span class="self-start tag bg-white text-primary">培训任务</span>
                <div class="relative space-y-4 mt-6">
                    <div v-for="s in trainingSummary" :key="s.label">
                        <div class="text-xs text-gray-500 mb-0.5">{{ s.label }}</div>
                        <div class="text-base font-bold text-primary">{{ s.value }}</div>
                    </div>
                </div>
            </div>

            <!-- 右：近3年对比分析（分段按钮切换指标） -->
            <div>
                <div class="text-sm font-medium text-gray-700 mb-3">近3年对比分析</div>
                <div class="flex items-center justify-between mb-3">
                    <!-- 图例：四个指标各自颜色（与下方分段按钮呼应） -->
                    <div class="flex items-center gap-4 text-xs text-gray-500">
                        <span v-for="(m, k) in metricMeta" :key="k" class="flex items-center gap-1.5">
                            <span class="w-2.5 h-2.5 rounded-full" :style="{ background: m.color }"></span>{{ m.name }}
                        </span>
                    </div>
                    <!-- 分段按钮：切换展示的指标 -->
                    <div class="flex rounded-md bg-bg-page p-0.5">
                        <button v-for="opt in [{ key: 'hour', name: '获得学时' }, { key: 'train', name: '完成培训' }, { key: 'course', name: '完成课程' }]"
                            :key="opt.key"
                            class="px-3 py-1 rounded text-xs transition-all"
                            :class="activeMetric === opt.key ? 'bg-white text-primary shadow-sm' : 'text-gray-500 hover:text-accent'"
                            @click="activeMetric = opt.key">
                            {{ opt.name }}
                        </button>
                    </div>
                </div>
                <VChart :option="trainingChartOption" height="260px" />
            </div>
        </div>
    </div>

    <!-- 成长轨迹：时间轴 -->
    <div v-else-if="activeTab === 'track'" class="card animate-fade-up">
        <div class="form-group-title">成长轨迹</div>
        <div class="relative pl-6">
            <!-- 竖向主线 -->
            <div class="absolute left-1.5 top-2 bottom-2 w-px bg-border-light"></div>
            <div v-for="(e, i) in trackEvents" :key="i" class="relative mb-5 last:mb-0">
                <div class="absolute -left-6 top-1.5 w-3 h-3 rounded-full bg-white border-2 border-primary"></div>
                <div class="flex items-center gap-3">
                    <span class="text-xs text-gray-400 font-mono">{{ e.date }}</span>
                    <span class="tag bg-primary/10 text-primary">{{ e.tag }}</span>
                </div>
                <div class="text-sm font-medium mt-1.5">{{ e.title }}</div>
                <div class="text-xs text-gray-500 mt-0.5">{{ e.desc }}</div>
            </div>
        </div>
    </div>

    <!-- 学时汇总：四个统计卡 + 学时分类汇总（饼图+列表） + 分类进度条 -->
    <!-- 课时汇总：年度预警 + 每月课时柱状图 + 月度明细 + Excel 导入（校级/部门管理者） -->
    <div v-else-if="activeTab === 'hours'" class="animate-fade-up">
        <div class="flex items-center justify-between mb-4 flex-wrap gap-3">
            <div class="text-sm text-gray-500">
                预警规则：专任教师年度累计 &lt; 200 课时、兼课教师 &lt; 60 课时触发预警
            </div>
            <div class="flex items-center gap-2">
                <a :href="monthlyHoursTemplateUrl()" class="btn-outline !py-1 !px-3 text-xs">⬇ 下载导入模板</a>
                <template v-if="canImportHours">
                    <input ref="monthlyFileInput" type="file" accept=".xlsx,.xls" class="hidden" @change="onMonthlyFileChange">
                    <button class="btn-primary !py-1 !px-3 text-xs" :disabled="monthlyImporting" @click="triggerMonthlyImport">
                        {{ monthlyImporting ? '导入中...' : '📥 导入 Excel' }}
                    </button>
                </template>
            </div>
        </div>

        <div class="grid grid-cols-4 gap-4 mb-5">
            <div v-for="s in monthlyStats" :key="s.label" class="card">
                <div class="text-xs text-gray-500 mb-2">{{ s.label }}</div>
                <div class="text-2xl font-bold" :class="s.color">
                    {{ s.value }}<span class="text-xs font-normal text-gray-400 ml-1">{{ s.unit }}</span>
                </div>
            </div>
        </div>

        <div v-if="monthlyHours" class="card mb-5">
            <div class="flex items-center justify-between mb-3 flex-wrap gap-2">
                <div class="form-group-title !mb-0">每月课时汇总</div>
                <span class="tag" :class="monthlyHours.warning ? 'bg-danger/10 text-danger' : 'bg-success/10 text-success'">
                    {{ monthlyHours.warning ? '⚠️ ' : '✅ ' }}{{ monthlyHours.warningText }}
                </span>
            </div>
            <VChart :option="monthlyChartOption" height="260px" />
        </div>

        <div v-if="monthlyHours" class="card">
            <div class="form-group-title">月度明细</div>
            <table class="w-full">
                <thead>
                    <tr>
                        <th class="table-th">月份</th>
                        <th class="table-th">当月课时</th>
                        <th class="table-th">累计课时</th>
                        <th class="table-th">备注</th>
                    </tr>
                </thead>
                <tbody>
                    <tr v-for="(m, idx) in monthlyHours.months" :key="m.month" class="table-row">
                        <td class="table-td">{{ m.month }} 月</td>
                        <td class="table-td font-medium" :class="Number(m.hours) > 0 ? 'text-primary' : 'text-gray-300'">{{ m.hours }}</td>
                        <td class="table-td text-gray-500">{{ cumulative(idx) }}</td>
                        <td class="table-td text-gray-400 text-xs">{{ Number(m.hours) === 0 ? '无记录' : '' }}</td>
                    </tr>
                </tbody>
            </table>
        </div>

        <div v-if="!monthlyHours" class="card text-center text-gray-400 py-8 text-sm">暂无课时数据</div>
    </div>

    <!-- 教师画像：五维得分列表 + 能力标签（按需求去掉雷达图，改为得分明细展示） -->
    <div v-else-if="activeTab === 'portrait'" class="grid grid-cols-2 gap-5 animate-fade-up">
        <div class="card">
            <div class="flex items-center justify-between mb-1">
                <div class="form-group-title !mb-0">五维能力得分</div>
                <button class="text-xs text-primary hover:underline" @click="ruleOpen = true">评分规则说明</button>
            </div>
            <div v-for="(d, i) in dimensions" :key="d" class="flex items-center justify-between text-sm py-3 border-b border-border-light last:border-0">
                <span class="text-gray-600">{{ d }}</span>
                <span v-if="!hasScore[i]" class="font-medium text-gray-400">待评价</span>
                <span v-else class="font-medium" :class="scores[i] >= 80 ? 'text-success' : scores[i] >= 60 ? 'text-accent' : 'text-danger'">
                    {{ scores[i] }} 分
                    <!-- 师德师风 0 分即一票否决，单独标红提示 -->
                    <span v-if="d === '师德师风' && scores[i] === 0" class="text-xs text-danger ml-1">（师德师风问题·一票否决）</span>
                </span>
            </div>
        </div>
        <div class="card">
            <div class="form-group-title">能力标签</div>
            <div class="flex flex-wrap gap-2">
                <span v-for="t in abilityTags" :key="t" class="tag bg-primary/10 text-primary">{{ t }}</span>
            </div>
        </div>
    </div>

    <!-- 教科研成果：统计卡 + 成果清单（只读，可查看/下载 PDF 资料） -->
    <div v-else-if="activeTab === 'achievement'" class="animate-fade-up">
        <div class="grid grid-cols-3 gap-4 mb-5">
            <div class="card">
                <div class="text-xs text-gray-500 mb-2">成果总数</div>
                <div class="text-2xl font-bold text-primary">{{ achievementCounts.total }}</div>
            </div>
            <div class="card">
                <div class="text-xs text-gray-500 mb-2">已审核</div>
                <div class="text-2xl font-bold text-success">{{ achievementCounts.audited }}</div>
            </div>
            <div class="card">
                <div class="text-xs text-gray-500 mb-2">待审核</div>
                <div class="text-2xl font-bold text-accent">{{ achievementCounts.pending }}</div>
            </div>
        </div>

        <div class="card">
            <div class="form-group-title">成果清单</div>
            <table class="w-full">
                <thead>
                    <tr>
                        <th class="table-th">类别</th>
                        <th class="table-th">分类</th>
                        <th class="table-th">成果名称</th>
                        <th class="table-th">获得时间</th>
                        <th class="table-th">资料</th>
                        <th class="table-th">状态</th>
                    </tr>
                </thead>
                <tbody>
                    <tr v-if="achievements.length === 0">
                        <td colspan="6" class="table-td text-center text-gray-400 py-8">暂无教科研成果</td>
                    </tr>
                    <tr v-for="(a, idx) in achievements" :key="a.id" class="table-row animate-row"
                        :style="{ animationDelay: (idx * 30) + 'ms' }">
                        <td class="table-td text-gray-500">{{ a.category }}</td>
                        <td class="table-td">
                            <span class="tag bg-primary/10 text-primary">{{ a.type }}</span>
                            <span v-if="a.subType" class="tag bg-gray-100 text-gray-500 ml-1">{{ a.subType }}</span>
                        </td>
                        <td class="table-td">
                            <div>{{ a.title }}</div>
                            <div v-if="a.content" class="text-xs text-gray-400 mt-0.5 truncate max-w-72">{{ a.content }}</div>
                        </td>
                        <td class="table-td text-gray-500">{{ a.achieveDate || '-' }}</td>
                        <td class="table-td">
                            <span class="text-primary text-sm cursor-pointer hover:opacity-70"
                                @click="openAchFiles(a)">{{ a.fileCount ?? 0 }} 份</span>
                        </td>
                        <td class="table-td">
                            <span class="tag" :class="achStatusClass(a.status)">{{ a.status }}</span>
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
    </div>

    <!-- 计划任务：教师本人可自助新增/改状态/删除，管理端查看时只读 -->
    <div v-else-if="activeTab === 'plan'" class="card animate-fade-up">
        <div class="form-group-title">计划任务</div>

        <!-- 新增任务表单（仅教师本人可见） -->
        <div v-if="canEditTask" class="flex gap-3 flex-wrap items-end mb-4 p-3 bg-bg-page rounded-md">
            <div class="flex-1 min-w-48">
                <label class="form-label">任务名称</label>
                <input v-model="taskForm.title" placeholder="如：参加教学能力大赛" class="form-input">
            </div>
            <div>
                <label class="form-label">计划完成时间</label>
                <input v-model="taskForm.deadline" type="date" class="form-input w-40">
            </div>
            <div>
                <label class="form-label">状态</label>
                <select v-model="taskForm.status" class="form-input w-28">
                    <option>未开始</option>
                    <option>进行中</option>
                    <option>已完成</option>
                </select>
            </div>
            <button class="btn-primary" :disabled="taskSaving" @click="handleAddTask">
                {{ taskSaving ? '保存中...' : '+ 新增任务' }}
            </button>
        </div>

        <table class="w-full task-table">
            <thead>
                <tr>
                    <th class="table-th">任务名称</th>
                    <th class="table-th">计划完成时间</th>
                    <th class="table-th">状态</th>
                    <th v-if="canEditTask" class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="planTasks.length === 0">
                    <td :colspan="canEditTask ? 4 : 3" class="table-td text-center text-gray-400">暂无任务，可在上方新增</td>
                </tr>
                <tr v-for="(t, idx) in planTasks" :key="t.id" class="table-row animate-row"
                    :class="{ 'is-editing': canEditTask && editingId === t.id }"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <!-- 编辑态：整行变为输入框 + 保存/取消 -->
                    <template v-if="canEditTask && editingId === t.id">
                        <td class="table-td">
                            <input v-model="editForm.title" autofocus class="form-input !py-1 text-sm">
                        </td>
                        <td class="table-td">
                            <input v-model="editForm.deadline" type="date" class="form-input !py-1 text-sm w-40">
                        </td>
                        <td class="table-td">
                            <select v-model="editForm.status" class="form-input !py-1 !px-2 text-sm w-28"
                                :class="statusClass(editForm.status)">
                                <option>未开始</option>
                                <option>进行中</option>
                                <option>已完成</option>
                            </select>
                        </td>
                        <td class="table-td">
                            <div class="flex gap-3">
                                <span class="text-primary text-sm cursor-pointer hover:opacity-70"
                                    @click="saveEdit(t)">{{ editSaving ? '保存中...' : '保存' }}</span>
                                <span class="text-gray-400 text-sm cursor-pointer hover:opacity-70"
                                    @click="cancelEdit">取消</span>
                            </div>
                        </td>
                    </template>
                    <!-- 只读态：文本 + 彩色状态标签 -->
                    <template v-else>
                        <td class="table-td">{{ t.title }}</td>
                        <td class="table-td text-gray-500">{{ t.deadline }}</td>
                        <td class="table-td">
                            <span class="tag" :class="statusClass(t.status)">{{ t.status }}</span>
                        </td>
                        <td v-if="canEditTask" class="table-td">
                            <div class="flex gap-3">
                                <span class="text-primary text-sm cursor-pointer hover:opacity-70"
                                    @click="startEdit(t)">编辑</span>
                                <span class="text-danger text-sm cursor-pointer hover:opacity-70"
                                    @click="handleDeleteTask(t)">删除</span>
                            </div>
                        </td>
                    </template>
                </tr>
            </tbody>
        </table>
    </div>

    <!-- AI 智能点评：对话式，围绕该教师能力自由提问，支持多轮追问 -->
    <div v-else-if="activeTab === 'ai'" class="card animate-fade-up">
        <div class="flex justify-between items-center mb-4">
            <div class="flex items-center gap-2">
                <div class="form-group-title mb-0">AI 智能点评</div>
                <!-- 模式标签：标明回答由规则引擎还是大模型生成 -->
                <span class="tag"
                    :class="chatMode === 'llm' ? 'bg-accent/10 text-accent' : 'bg-primary/10 text-primary'">
                    {{ chatMode === 'llm' ? '大模型对话' : chatMode === 'rule' ? '规则引擎对话' : '对话中' }}
                </span>
            </div>
            <button class="text-xs text-gray-500 hover:text-accent transition-colors" @click="resetChat">
                清空对话
            </button>
        </div>

        <!-- 消息区：ref 用于每次新消息后自动滚到底部 -->
        <div ref="chatBox" class="h-80 overflow-y-auto pr-1 mb-4 space-y-3">
            <div v-for="(m, i) in chatMessages" :key="i"
                class="flex gap-2 animate-chat-in" :class="m.role === 'user' ? 'justify-end' : 'justify-start'">
                <div v-if="m.role === 'assistant'"
                    class="w-7 h-7 rounded-full bg-primary/10 text-primary text-xs flex items-center justify-center flex-shrink-0">
                    AI</div>
                <div class="max-w-[78%] px-3.5 py-2.5 rounded-md text-sm leading-relaxed whitespace-pre-wrap"
                    :class="m.role === 'user'
                        ? 'bg-primary text-white'
                        : 'bg-bg-page text-gray-700 border border-border-light'">
                    {{ m.content }}<span v-if="m.typing" class="text-primary animate-pulse">▍</span>
                </div>
            </div>

            <!-- 思考中提示 -->
            <div v-if="chatting" class="flex gap-2">
                <div class="w-7 h-7 rounded-full bg-primary/10 text-primary text-xs flex items-center justify-center flex-shrink-0">
                    AI</div>
                <div class="px-3.5 py-2.5 rounded-md text-sm bg-bg-page text-gray-400 border border-border-light">
                    正在分析该教师的能力数据...</div>
            </div>
        </div>

        <!-- 快捷问题：点击即发送，演示时不必手动输入 -->
        <div class="flex flex-wrap gap-2 mb-3">
            <div v-for="q in quickQuestions" :key="q"
                class="px-3 py-1.5 rounded-md text-xs text-gray-600 bg-bg-page border border-border-light cursor-pointer hover:text-primary hover:border-primary/30 transition-colors"
                @click="askAi(q)">
                {{ q }}
            </div>
        </div>

        <!-- 输入区：回车或点发送均可 -->
        <div class="flex gap-2">
            <input v-model="chatInput" :disabled="chatting"
                @keyup.enter="askAi(chatInput.trim())"
                placeholder="问点什么，例如：他的科研能力怎么样？"
                class="flex-1 px-3 py-2 border border-border-light rounded-md text-sm focus:outline-none focus:border-primary transition-colors">
            <button class="btn-primary px-4 py-2 text-sm disabled:opacity-60"
                :disabled="chatting || typing || !chatInput.trim()" @click="askAi(chatInput.trim())">
                发送
            </button>
        </div>

        <div class="text-xs text-gray-400 mt-3">
            回答由{{ chatMode === 'llm' ? '大模型' : '规则引擎' }}基于该教师五维得分生成，仅供教学参考。
        </div>
    </div>

    <!-- 五维评分规则说明弹窗 -->
    <Transition name="modal">
        <div v-if="ruleOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[620px] max-h-[80vh] overflow-y-auto p-6">
                <div class="text-lg font-bold text-primary mb-1">五维评分规则</div>
                <div class="text-xs text-gray-400 mb-4">各项满分 100 分，按培训学时、教科研成果、计划任务、学历职称等业务数据自动计算</div>
                <div class="space-y-4">
                    <div v-for="r in scoreRules" :key="r.dim" class="border-b border-border-light pb-3 last:border-0 last:pb-0">
                        <div class="flex items-center gap-2 mb-2">
                            <span class="tag bg-primary/10 text-primary">{{ r.dim }}</span>
                            <span class="text-xs text-gray-500">基础分 {{ r.base }} 分</span>
                        </div>
                        <ul class="text-sm text-gray-600 space-y-1 list-disc pl-5">
                            <li v-for="(it, i) in r.items" :key="i">{{ it }}</li>
                        </ul>
                    </div>
                </div>
                <div class="flex justify-end mt-6">
                    <button class="btn-outline" @click="ruleOpen = false">关闭</button>
                </div>
            </div>
        </div>
    </Transition>

    <!-- 教科研成果 PDF 资料查看弹窗（只读：仅查看/下载） -->
    <Transition name="modal">
        <div v-if="achFileOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[480px] p-6">
                <div class="text-lg font-bold text-primary mb-4">{{ achFileTitle }}</div>
                <div v-if="achFileLoading" class="text-sm text-gray-400 py-4 text-center">加载中...</div>
                <div v-else-if="achFiles.length === 0" class="text-sm text-gray-400 py-4 text-center">暂无资料</div>
                <div v-else class="space-y-2">
                    <div v-for="f in achFiles" :key="f.id"
                        class="flex items-center justify-between bg-bg-page px-3 py-2 rounded text-sm">
                        <a :href="fileDownloadUrl(f.id, store.currentUser?.userId)" target="_blank"
                            class="text-primary hover:underline truncate flex-1">📄 {{ f.fileName }}</a>
                        <span class="text-xs text-gray-400 ml-2 shrink-0">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
                    </div>
                </div>
                <div class="flex justify-end mt-6">
                    <button class="btn-outline" @click="achFileOpen = false">关闭</button>
                </div>
            </div>
        </div>
    </Transition>

    <!-- 继续教育上报弹窗（教师本人：填写记录 + 上传 PDF 凭证） -->
    <Transition name="modal">
        <div v-if="eduModalOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[560px] p-6">
                <div class="text-lg font-bold text-primary mb-1">{{ eduEditingId ? '编辑继续教育记录' : '上报继续教育记录' }}</div>
                <div class="text-xs text-gray-400 mb-4">不同学习平台无法自动同步，请上传学习证明（PDF），提交后由部门管理者审核</div>
                <div class="space-y-4">
                    <div>
                        <label class="form-label">学习内容 *</label>
                        <input v-model="eduForm.content" class="form-input" placeholder="如：新时代教师专业发展专题培训">
                    </div>
                    <div>
                        <label class="form-label">平台/单位/机构 *</label>
                        <input v-model="eduForm.platform" class="form-input" placeholder="如：国家中小学智慧教育平台">
                    </div>
                    <div class="grid grid-cols-3 gap-4">
                        <div>
                            <label class="form-label">学时 *</label>
                            <input v-model="eduForm.hours" type="number" min="0.5" step="0.5" class="form-input" placeholder="如 10">
                        </div>
                        <div>
                            <label class="form-label">专业/公共</label>
                            <select v-model="eduForm.hourType" class="form-input">
                                <option v-for="t in eduHourTypes" :key="t">{{ t }}</option>
                            </select>
                        </div>
                        <div>
                            <label class="form-label">线上/线下</label>
                            <select v-model="eduForm.mode" class="form-input">
                                <option v-for="m in eduModes" :key="m">{{ m }}</option>
                            </select>
                        </div>
                    </div>
                    <div>
                        <label class="form-label">PDF 证明材料 {{ eduEditingId ? '（可追加）' : '*' }}</label>
                        <div v-if="eduExistingFiles.length" class="space-y-1 mb-2">
                            <div v-for="f in eduExistingFiles" :key="f.id"
                                class="flex items-center justify-between bg-bg-page px-3 py-1.5 rounded text-sm">
                                <a :href="eduFileDownloadUrl(f.id, store.currentUser?.userId)" target="_blank" class="text-primary hover:underline truncate">📄 {{ f.fileName }}</a>
                                <span class="text-red-500 text-xs cursor-pointer ml-2 shrink-0" @click="removeEduExistingFile(f)">删除</span>
                            </div>
                        </div>
                        <div v-if="eduNewFiles.length" class="space-y-1 mb-2">
                            <div v-for="(f, i) in eduNewFiles" :key="i"
                                class="flex items-center justify-between bg-primary/5 px-3 py-1.5 rounded text-sm">
                                <span class="truncate">📄 {{ f.name }}</span>
                                <span class="text-red-500 text-xs cursor-pointer ml-2 shrink-0" @click="removeEduNewFile(i)">移除</span>
                            </div>
                        </div>
                        <input ref="eduFileInput" type="file" accept="application/pdf" multiple class="hidden" @change="onEduFileChange">
                        <button class="btn-outline text-sm" @click="eduFileInput.click()">选择 PDF 资料</button>
                        <div class="text-xs text-gray-400 mt-1">仅支持 PDF；审核通过后自动计入继续教育学时</div>
                    </div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" @click="eduModalOpen = false">取消</button>
                    <button class="btn-primary" :disabled="eduSaving" @click="saveEdu">{{ eduSaving ? '提交中...' : '提交' }}</button>
                </div>
            </div>
        </div>
    </Transition>

    <!-- 继续教育资料查看弹窗 -->
    <Transition name="modal">
        <div v-if="eduFileOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[480px] p-6">
                <div class="text-lg font-bold text-primary mb-4">{{ eduFileTitle }}</div>
                <div v-if="eduFileLoading" class="text-sm text-gray-400 py-4 text-center">加载中...</div>
                <div v-else-if="eduFileList.length === 0" class="text-sm text-gray-400 py-4 text-center">暂无资料</div>
                <div v-else class="space-y-2">
                    <div v-for="f in eduFileList" :key="f.id"
                        class="flex items-center justify-between bg-bg-page px-3 py-2 rounded text-sm">
                        <a :href="eduFileDownloadUrl(f.id, store.currentUser?.userId)" target="_blank"
                            class="text-primary hover:underline truncate flex-1">📄 {{ f.fileName }}</a>
                        <span class="text-xs text-gray-400 ml-2 shrink-0">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
                    </div>
                </div>
                <div class="flex justify-end mt-6">
                    <button class="btn-outline" @click="eduFileOpen = false">关闭</button>
                </div>
            </div>
        </div>
    </Transition>
</template>
