// @author skye17
// 教师画像 composable：把六路数据请求 + 各模块的交互 handler 收口在这里
// 子组件只负责接收数据并渲染，不各自发起网络请求
// 拆分后 TPortrait.vue 只剩 props 解析 + composable 初始化 + 模板骨架
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { getTeacherByEmpNo, listTeachers } from '@/api/teacher'
import { getDimensions } from '@/api/meta'
import { chatTeacher } from '@/api/ai'
import { listScores } from '@/api/score'
import { getTrainingProfile } from '@/api/training'
import { listPlanTasks, addPlanTask, updatePlanTask, deletePlanTask } from '@/api/planTask'
import { listMyAchievements, listFiles, fileDownloadUrl } from '@/api/achievement'
import {
    listMyEduRecords, addEduRecord, updateEduRecord, deleteEduRecord,
    addEduFiles, deleteEduFile, listEduFiles, eduFileDownloadUrl
} from '@/api/eduRecord'
import { getMonthlyHours, importMonthlyHours, monthlyHoursTemplateUrl } from '@/api/monthlyHours'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

/**
 * 组装教师画像所需的全部状态与方法
 * @param {{ empNo?: string, embedded?: boolean }} options 父组件传入的场景参数
 * @returns 响应式数据 + 交互 handler + 派生 computed
 */
export function usePortrait({ empNo: propEmpNo = '', embedded = false } = {}) {
    const auth = useAuthStore()
    const ui = useUiStore()

    // ---------- 查看对象 ----------
    const teacher = ref({})
    const loading = ref(false)
    const error = ref('')

    const ownEmpNo = computed(() => auth.empNo || '')
    const isOwn = computed(() => !propEmpNo && !!ownEmpNo.value)
    const showSelector = computed(() => !propEmpNo && !ownEmpNo.value)

    const teacherOptions = ref([])
    const selectedEmpNo = ref('')
    const currentEmpNo = computed(() => propEmpNo || ownEmpNo.value || selectedEmpNo.value)

    // ---------- 各模块数据 ----------
    const scoreList = ref([])
    const profile = ref(null)          // 培训画像聚合
    const planTasks = ref([])
    const achievements = ref([])
    const eduRecords = ref([])
    const monthlyHours = ref(null)
    const monthlyYear = ref(new Date().getFullYear())
    const profileError = ref('')
    const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])

    // ---------- 教师下拉列表 ----------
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
            ui.error(e.message)
        }
    }

    async function load() {
        resetChat()
        scoreList.value = []
        profile.value = null
        planTasks.value = []
        achievements.value = []
        eduRecords.value = []
        monthlyHours.value = null
        editingId.value = null
        profileError.value = ''

        const empNo = currentEmpNo.value
        if (!empNo) {
            teacher.value = {}
            return
        }

        loading.value = true
        error.value = ''
        try {
            teacher.value = await getTeacherByEmpNo(empNo)
            const [scoreRes, profileRes, taskRes, achRes, eduRes, monthRes] = await Promise.allSettled([
                listScores(empNo),
                getTrainingProfile(empNo),
                listPlanTasks(empNo),
                listMyAchievements(empNo, auth.user?.userId),
                listMyEduRecords(empNo, auth.user?.userId),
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
            ui.error(e.message)
        } finally {
            loading.value = false
        }
    }

    // ---------- 资料卡六项信息 ----------
    const infoFields = computed(() => [
        { label: '所属部门', value: teacher.value.dept },
        { label: '政治面貌', value: teacher.value.political },
        { label: '教龄', value: teacher.value.teachYears ? teacher.value.teachYears + ' 年' : '' },
        { label: '联系电话', value: teacher.value.phone },
        { label: '最高学历', value: teacher.value.education },
        { label: '参加工作时间', value: teacher.value.employDate }
    ])

    // ============================================================
    // 继续教育记录（教师本人上报，二级权限审核）
    // ============================================================
    const canReport = computed(() => isOwn.value)
    const eduHourTypes = ['公共', '专业']
    const eduModes = ['线上', '线下']

    const eduModalOpen = ref(false)
    const eduEditingId = ref(null)
    const eduEditingStatus = ref('')
    const eduSaving = ref(false)
    const eduForm = reactive({ content: '', platform: '', hours: '', hourType: '公共', mode: '线上' })
    const eduExistingFiles = ref([])
    const eduNewFiles = ref([])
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
            eduExistingFiles.value = await listEduFiles(r.id, auth.user?.userId)
        } catch (e) {
            ui.error(e.message)
        }
    }

    function onEduFileChange(e) {
        const picked = Array.from(e.target.files || [])
        const invalid = picked.filter(f => !f.name.toLowerCase().endsWith('.pdf'))
        if (invalid.length) ui.warn('仅支持 PDF 格式证明材料：' + invalid.map(f => f.name).join('、'))
        eduNewFiles.value.push(...picked.filter(f => f.name.toLowerCase().endsWith('.pdf')))
        if (eduFileInput.value) eduFileInput.value.value = ''
    }

    function removeEduNewFile(i) {
        eduNewFiles.value.splice(i, 1)
    }

    async function removeEduExistingFile(f) {
        const ok = await ui.confirm({
            title: '删除附件',
            description: `确定删除附件「${f.fileName}」吗？`,
            confirmText: '删除',
            danger: true
        })
        if (!ok) return
        try {
            await deleteEduFile(eduEditingId.value, f.id, teacher.value.empNo)
            eduExistingFiles.value = eduExistingFiles.value.filter(x => x.id !== f.id)
        } catch (e) {
            ui.error(e.message)
        }
    }

    async function saveEdu() {
        if (!eduForm.content.trim()) { ui.warn('请填写学习内容'); return }
        if (!eduForm.platform.trim()) { ui.warn('请填写平台/单位/机构'); return }
        const hours = Number(eduForm.hours)
        if (!hours || hours <= 0) { ui.warn('请填写大于 0 的学时'); return }
        if (!eduEditingId.value && eduNewFiles.value.length === 0) { ui.warn('请上传至少一份 PDF 证明材料'); return }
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
                ui.success('上报已提交，等待审核')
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
                ui.success('记录已保存')
            }
            eduModalOpen.value = false
            await load()
        } catch (e) {
            ui.error(e.message)
        } finally {
            eduSaving.value = false
        }
    }

    async function removeEdu(r) {
        const ok = await ui.confirm({
            title: '删除记录',
            description: `确定删除「${r.content}」这条上报记录吗？`,
            confirmText: '删除',
            danger: true
        })
        if (!ok) return
        try {
            await deleteEduRecord(r.id, teacher.value.empNo)
            ui.success('记录已删除')
            await load()
        } catch (e) {
            ui.error(e.message)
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
            eduFileList.value = await listEduFiles(r.id, auth.user?.userId)
        } catch (e) {
            ui.error(e.message)
        } finally {
            eduFileLoading.value = false
        }
    }

    // ============================================================
    // 教科研成果 PDF 查看
    // ============================================================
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
            achFiles.value = await listFiles(a.id, auth.user?.userId)
        } catch (e) {
            ui.error(e.message)
        } finally {
            achFileLoading.value = false
        }
    }

    // ============================================================
    // 计划任务 CRUD
    // ============================================================
    const taskForm = reactive({ title: '', deadline: '', status: '未开始' })
    const taskSaving = ref(false)
    const canEditTask = computed(() => !propEmpNo && !!ownEmpNo.value)

    const editingId = ref(null)
    const editForm = reactive({ title: '', deadline: '', status: '未开始' })
    const editSaving = ref(false)

    function statusType(status) {
        if (status === '已完成') return 'ok'
        if (status === '进行中') return 'navy'
        return 'muted'
    }

    async function reloadTasks() {
        const empNo = teacher.value?.empNo
        if (!empNo) return
        planTasks.value = await listPlanTasks(empNo)
    }

    async function handleAddTask() {
        if (!taskForm.title.trim()) { ui.warn('请填写任务名称'); return }
        if (!taskForm.deadline) { ui.warn('请选择计划完成时间'); return }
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
            ui.success('任务已新增')
        } catch (e) {
            ui.error(e.message)
        } finally {
            taskSaving.value = false
        }
    }

    function startEdit(t) {
        editingId.value = t.id
        editForm.title = t.title
        editForm.deadline = t.deadline
        editForm.status = t.status
    }

    function cancelEdit() {
        editingId.value = null
    }

    async function saveEdit(t) {
        if (!editForm.title.trim()) { ui.warn('请填写任务名称'); return }
        if (!editForm.deadline) { ui.warn('请选择计划完成时间'); return }
        editSaving.value = true
        try {
            await updatePlanTask(t.id, {
                empNo: teacher.value.empNo,
                title: editForm.title.trim(),
                deadline: editForm.deadline,
                status: editForm.status
            })
            t.title = editForm.title.trim()
            t.deadline = editForm.deadline
            t.status = editForm.status
            editingId.value = null
            ui.success('任务已保存')
        } catch (e) {
            ui.error(e.message)
        } finally {
            editSaving.value = false
        }
    }

    async function handleDeleteTask(t) {
        const ok = await ui.confirm({
            title: '删除任务',
            description: `确定删除任务「${t.title}」吗？`,
            confirmText: '删除',
            danger: true
        })
        if (!ok) return
        try {
            await deletePlanTask(t.id, teacher.value.empNo)
            await reloadTasks()
            ui.success('任务已删除')
        } catch (e) {
            ui.error(e.message)
        }
    }

    // ============================================================
    // 课时汇总：Excel 导入
    // ============================================================
    const canImportHours = computed(() => ['admin', 'dept'].includes(auth.role))
    const monthlyFileInput = ref(null)
    const monthlyImporting = ref(false)

    function triggerMonthlyImport() {
        if (monthlyFileInput.value) monthlyFileInput.value.click()
    }

    function cumulative(idx) {
        const months = monthlyHours.value?.months || []
        return months.slice(0, idx + 1).reduce((a, b) => a + Number(b.hours), 0).toFixed(1)
    }

    async function onMonthlyFileChange(e) {
        const file = (e.target.files || [])[0]
        if (!file) return
        if (!/\.(xlsx|xls)$/i.test(file.name)) {
            ui.warn('仅支持 Excel 文件（.xlsx/.xls）')
            e.target.value = ''
            return
        }
        monthlyImporting.value = true
        try {
            const fd = new FormData()
            fd.append('file', file)
            const r = await importMonthlyHours(fd, auth.user?.userId, monthlyYear.value)
            ui.success(`导入成功：${r.teacherCount} 位教师，共 ${r.cellCount} 个月度课时`)
            await load()
        } catch (err) {
            ui.error(err.message)
        } finally {
            monthlyImporting.value = false
            e.target.value = ''
        }
    }

    // ============================================================
    // 能力画像：五维得分 + 评分规则
    // ============================================================
    const scores = computed(() => dimensions.value.map(d => {
        const row = scoreList.value.find(s => s.dimName === d)
        return row ? Number(row.score) : 0
    }))
    const hasScore = computed(() => dimensions.value.map(d => scoreList.value.some(s => s.dimName === d)))

    function scoreTone(s) {
        if (s < 60) return 'is-danger'
        if (s < 70) return 'is-warn'
        if (s < 75) return 'is-brass'
        return 'is-ok'
    }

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

    // ============================================================
    // AI 智能点评
    // ============================================================
    const chatMessages = ref([])
    const chatInput = ref('')
    const chatting = ref(false)
    const typing = ref(false)
    const chatMode = ref('')
    const chatBox = ref(null)
    let typeToken = 0

    const quickQuestions = ['这位教师的优势和短板是什么？', '各项能力得分如何？', '请给出针对性的改进建议']

    async function askAi(question, showUser = true) {
        if (chatting.value || typing.value || !question) return
        if (!teacher.value.empNo) return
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
            chatMessages.value.push({ role: 'assistant', content: '', typing: true })
            chatting.value = false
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

    async function typeOut(message, text) {
        const token = ++typeToken
        message.typing = true
        for (let i = 1; i <= text.length; i++) {
            if (token !== typeToken) return
            message.content = text.slice(0, i)
            scrollChat()
            await new Promise(r => setTimeout(r, 20))
        }
        message.typing = false
    }

    function scrollChat() {
        const el = chatBox.value
        if (el) el.scrollTop = el.scrollHeight
    }

    function resetChat() {
        typeToken++
        typing.value = false
        chatMessages.value = []
        chatMode.value = ''
        chatInput.value = ''
    }

    // ============================================================
    // 页签切换时的副作用（AI 开场总结）
    // ============================================================
    function watchActiveTab(activeTabRef) {
        watch(activeTabRef, t => {
            if (t === 'ai' && teacher.value.empNo && !chatMessages.value.length && !chatting.value) {
                askAi('请总结这位教师的能力表现', false)
            }
        })
    }

    // ============================================================
    // 生命周期入口：父组件 mounted 时调用
    // ============================================================
    async function setup() {
        await loadOptions()
        load()
        try {
            dimensions.value = await getDimensions()
        } catch (e) {
            // 保留默认维度，页面仍可渲染
        }
    }

    // watch(propEmpNo) / watch(selectedEmpNo) —— 由父组件在模板里处理或这里暴露
    return {
        // 基础状态
        teacher, loading, error, profileError,
        ownEmpNo, isOwn, showSelector,
        teacherOptions, selectedEmpNo, currentEmpNo,
        scoreList, profile, planTasks, achievements, eduRecords, monthlyHours,
        monthlyYear, dimensions,

        // 计算属性
        infoFields,
        scores, hasScore,
        canEditTask, canImportHours, canReport,

        // 加载 / 生命周期
        loadOptions, load, setup,
        watchActiveTab,

        // 继续教育弹窗
        eduModalOpen, eduEditingId, eduEditingStatus, eduSaving, eduForm,
        eduExistingFiles, eduNewFiles, eduFileInput,
        eduHourTypes, eduModes,
        openEduAdd, openEduEdit, onEduFileChange, removeEduNewFile, removeEduExistingFile,
        saveEdu, removeEdu,
        eduFileOpen, eduFileTitle, eduFileList, eduFileLoading, openEduFiles,

        // 教科研成果 PDF
        achFileOpen, achFiles, achFileTitle, achFileLoading, openAchFiles,

        // 计划任务
        taskForm, taskSaving, editingId, editForm, editSaving,
        statusType, handleAddTask, startEdit, cancelEdit, saveEdit, handleDeleteTask, reloadTasks,

        // 课时汇总
        monthlyFileInput, monthlyImporting, triggerMonthlyImport, cumulative, onMonthlyFileChange,

        // 能力画像
        ruleOpen, scoreRules, scoreTone, abilityTags,

        // AI 智能点评
        chatMessages, chatInput, chatting, typing, chatMode, chatBox,
        quickQuestions, askAi, resetChat
    }
}
