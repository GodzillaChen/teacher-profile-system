<script setup>
// @author skye17
// 教师端 - 基本信息（对应原 HTML renderTeacherProfile）
// 数据已接入后端：登录账号（t_user.emp_no）关联教师档案（t_teacher.emp_no），
// 进入页面按工号拉取真实档案；点"编辑信息"把档案回填进教师信息弹窗保存
// 页面用「字段配置数组 + v-for」驱动渲染，避免重复书写相同的展示结构
import { onMounted, ref, watch } from 'vue'
import { store } from '../store.js'
import { getTeacherByEmpNo } from '../api/teacher.js'

const p = ref({})      // 当前登录教师的档案数据（Teacher 实体字段名）
const loading = ref(false)
const error = ref('')

// 拉取档案：管理类账号没有 empNo，显示空档案（模板统一显示 '-'）
async function load() {
    const empNo = store.currentUser && store.currentUser.empNo
    if (!empNo) { p.value = {}; return }
    loading.value = true
    error.value = ''
    try {
        p.value = await getTeacherByEmpNo(empNo)
    } catch (e) {
        error.value = e.message
        p.value = {}
    } finally {
        loading.value = false
    }
}

// 各分区字段配置：label 显示名 / key 档案字段名（与后端 Teacher 实体一致）/ span 占的栅格列数 / suffix 单位后缀
const basicFields = [
    { label: '职工属性', key: 'employStatus' },
    { label: '姓名', key: 'name' },
    { label: '性别', key: 'gender' },
    { label: '民族', key: 'ethnicity' },
    { label: '政治面貌', key: 'political' },
    { label: '联系电话', key: 'phone' },
    { label: '年龄', key: 'age', suffix: ' 岁' }
]

const workFields = [
    { label: '入职时间', key: 'employDate' },
    { label: '离职时间', key: 'quitDate' },
    { label: '从教年限', key: 'teachYears', suffix: ' 年' },
    { label: '教师序列职称', key: 'title' },
    { label: '所属部门', key: 'dept', span: 'col-span-2' },
    { label: '岗位大类', key: 'postCategory' },
    { label: '教师类型', key: 'teacherType' },
    // 师德师风一票否决：正常 100 分，存在问题 0 分
    { label: '师德师风', key: 'ethicsIssue', span: 'col-span-2', format: p => (p.ethicsIssue === 1 ? '存在师德师风问题（0 分）' : '正常（100 分）') }
]

const certFields = [
    { label: '教师资格证类型', key: 'teachCert' },
    { label: '职业资格证书', key: 'jobCert', span: 'col-span-2' }
]

const eduFields = [
    { label: '最高学历', key: 'education' },
    { label: '学位', key: 'degree' },
    { label: '学习性质', key: 'studyType' },
    { label: '所学专业', key: 'major' },
    { label: '毕业学校', key: 'graduateSchool', span: 'col-span-4' }
]

// 编辑信息：把当前档案整份回填进教师信息弹窗（edit 模式），
// 弹窗保存走已有的 PUT /api/teachers/{id}，成功后 teacherListVersion +1 触发下方 watch 刷新
function openEdit() {
    if (!p.value.id) { alert('当前账号未关联教师档案，无法编辑'); return }
    Object.assign(store.teacherForm, p.value)
    store.editingTeacherId = p.value.id
    store.teacherInfoModalType = 'edit'
}

// 档案被弹窗编辑保存后自动重新拉取，页面数据保持最新
watch(() => store.teacherListVersion, load)

// 首次进入页面自动加载
onMounted(load)
</script>

<template>
    <div class="mb-5 flex justify-between items-center">
        <div>
            <h2 class="text-xl font-bold text-primary">教师基本信息</h2>
            <p class="text-gray-500 text-sm mt-1">查看与维护个人档案信息</p>
        </div>
        <button class="btn-outline text-sm" @click="openEdit">✏️ 编辑信息</button>
    </div>
    <div v-if="loading" class="card text-center text-gray-400 py-8 text-sm">加载中...</div>
    <div v-else-if="error" class="card text-center text-danger py-8 text-sm">{{ error }}</div>
    <template v-else>
        <div class="card mb-5">
            <div class="form-group-title">基本属性</div>
            <div class="grid grid-cols-4 gap-4">
                <div v-for="f in basicFields" :key="f.key" class="py-2">
                    <div class="text-xs text-gray-500 mb-1">{{ f.label }}</div>
                    <div class="text-sm font-medium">{{ p[f.key] || '-' }}{{ f.suffix || '' }}</div>
                </div>
            </div>
        </div>
        <div class="card mb-5">
            <div class="form-group-title">工作信息</div>
            <div class="grid grid-cols-4 gap-4">
                <div v-for="f in workFields" :key="f.key" class="py-2" :class="f.span">
                    <div class="text-xs text-gray-500 mb-1">{{ f.label }}</div>
                    <div class="text-sm font-medium">{{ f.format ? f.format(p) : (p[f.key] || '-') }}{{ f.format ? '' : (f.suffix || '') }}</div>
                </div>
            </div>
        </div>
        <div class="card mb-5">
            <div class="form-group-title">资质证书</div>
            <div class="grid grid-cols-3 gap-4">
                <div v-for="f in certFields" :key="f.key" class="py-2" :class="f.span">
                    <div class="text-xs text-gray-500 mb-1">{{ f.label }}</div>
                    <div class="text-sm font-medium">{{ p[f.key] || '-' }}</div>
                </div>
            </div>
        </div>
        <div class="card">
            <div class="form-group-title">学历信息</div>
            <div class="grid grid-cols-4 gap-4">
                <div v-for="f in eduFields" :key="f.key" class="py-2" :class="f.span">
                    <div class="text-xs text-gray-500 mb-1">{{ f.label }}</div>
                    <div class="text-sm font-medium">{{ p[f.key] || '-' }}</div>
                </div>
            </div>
        </div>
    </template>
</template>
