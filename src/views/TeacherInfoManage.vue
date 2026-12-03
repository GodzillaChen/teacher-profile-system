<script setup>
// @author skye17
// 校级管理端 - 教师信息管理（对应原 HTML renderTeacherInfoManage）
// 数据已从 mock 切换为真实后端接口（Spring Boot + MySQL，见 src/api/teacher.js）：
//   列表 = GET /api/teachers（分页 + 搜索），删除 = DELETE /api/teachers/{id}
//   新增/编辑/查看弹窗提交 = POST / PUT（逻辑在 TeacherInfoModal.vue，保存后触发刷新信号）
import { computed, onMounted, ref, watch } from 'vue'
import { store } from '../store.js'
import { listTeachers, deleteTeacher } from '../api/teacher.js'
import { titles, educations } from '../data/constants.js'
import PaginationBar from '../components/PaginationBar.vue'

// 部门管理者（2 级）：只能查看/编辑本部门教师，且不能新增、导入、删除
const isDept = computed(() => store.currentUser?.role === 'dept')

// ---------- 列表状态 ----------
const records = ref([])     // 当前页数据
const total = ref(0)        // 总条数（后端 COUNT 统计）
const pages = ref(1)        // 总页数
const loading = ref(false)  // 请求中标记：true 时按钮禁用 + 表格显示"加载中"
const error = ref('')       // 错误提示（后端没启动等）

// ---------- 查询条件（与搜索区输入框双向绑定） ----------
const keyword = ref('')     // 姓名/工号关键词
const dept = ref(isDept.value ? (store.currentUser?.dept || '') : '') // 部门（部门管理者固定为本部门）
const title = ref('')       // 职称（空串 = 全部）
const education = ref('')   // 学历（空串 = 全部）
const pageNum = ref(1)      // 当前页码
const pageSize = 10         // 每页条数（写死 10，跟后端上限 100 的防御逻辑呼应）

// 查询教师列表：把查询条件发给后端，用返回值整体替换表格数据
async function load() {
    loading.value = true
    error.value = ''
    try {
        // 空串参数不传，避免后端把空串当成筛选条件
        const data = await listTeachers({
            pageNum: pageNum.value,
            pageSize,
            keyword: keyword.value || undefined,
            dept: dept.value || undefined,
            title: title.value || undefined,
            education: education.value || undefined
        })
        records.value = data.records || []
        total.value = data.total || 0
        pages.value = data.pages || 1
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

// 条件查询按钮：重置到第 1 页再查（改条件后原页码可能已越界）
function search() {
    pageNum.value = 1
    load()
}

// 重置按钮：清空所有条件回到第一页
function reset() {
    keyword.value = ''
    // 部门管理者重置后仍锁定本部门，避免越权查看其他部门
    dept.value = isDept.value ? (store.currentUser?.dept || '') : ''
    title.value = ''
    education.value = ''
    pageNum.value = 1
    load()
}

// 翻页
function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
    load()
}

// 删除教师：confirm 确认 → 调后端 → 刷新列表（后端删除失败会弹错误提示）
async function remove(row) {
    if (!confirm(`确定删除教师「${row.name}」（${row.empNo}）吗？删除后不可恢复`)) return
    try {
        await deleteTeacher(row.id, store.currentUser?.userId)
        alert('删除成功')
        // 若当前页只剩最后一条且不是第 1 页，删完回退一页
        if (records.value.length === 1 && pageNum.value > 1) pageNum.value--
        load()
    } catch (e) {
        alert(e.message)
    }
}

// ---------- 打开弹窗 ----------
// 新增：清空表单填默认值
// 注意：必须把 id/status/createTime/updateTime 一并重置——查看/编辑时 Object.assign(row)
// 会把这些后端字段残留进表单，若只重置 19 个表单字段，下次新增会带着旧 id 提交，
// 触发主键冲突且被后端误报为"工号已存在"（undefined 字段 JSON 序列化时会被丢弃）
function openAdd() {
    Object.assign(store.teacherForm, {
        id: null, status: 1, createTime: undefined, updateTime: undefined,
        empNo: '', name: '', gender: '男', age: null, ethnicity: '汉族',
        political: '群众', phone: '', employDate: '', quitDate: '',
        teachYears: null, title: '', dept: '', employStatus: '在职',
        postCategory: '', teacherType: '', ethicsIssue: 0, ethicsRemark: '',
        teachCert: '', jobCert: '', education: '', degree: '',
        studyType: '', graduateSchool: '', major: ''
    })
    store.editingTeacherId = null
    store.teacherInfoModalType = 'add'
}

// 编辑/查看：把行数据拷贝进表单（浅拷贝即可，表单字段都是基本类型）
function openFor(row, type) {
    Object.assign(store.teacherForm, row)
    // date 输入框只认 'YYYY-MM-DD'，后端返回的 LocalDate 本身就是这个格式，无需转换
    store.editingTeacherId = row.id
    store.teacherInfoModalType = type
}

// 弹窗保存成功后：teacherListVersion 变化触发重新查询（v-model + watch 解耦弹窗与列表）
watch(() => store.teacherListVersion, load)

// 首次进入页面自动加载第 1 页
onMounted(load)
</script>

<template>
    <!-- 标题已由外层「系统管理」页签提供，这里只保留操作按钮 -->
    <div class="mb-5 flex justify-end gap-2">
        <template v-if="!isDept">
            <button class="btn-outline text-sm" @click="store.showImportModal = true">📥 批量导入</button>
            <button class="btn-primary text-sm" @click="openAdd">+ 新增教师</button>
        </template>
        <span v-else class="text-sm text-gray-500">仅可查看与编辑本部门（{{ store.currentUser.dept }}）教师信息</span>
    </div>
    <!-- 搜索区：v-model 把输入值同步给查询条件，点"查询"发请求 -->
    <div class="card mb-4">
        <div class="flex gap-3 flex-wrap">
            <input v-model="keyword" placeholder="搜索姓名/工号" class="form-input w-48" @keyup.enter="search">
            <select v-model="dept" class="form-input w-36" :disabled="isDept">
                <option value="">全部部门</option>
                <option v-for="d in store.deptList" :key="d">{{ d }}</option>
            </select>
            <select v-model="title" class="form-input w-36">
                <option value="">全部职称</option>
                <option v-for="t in titles" :key="t">{{ t }}</option>
            </select>
            <select v-model="education" class="form-input w-36">
                <option value="">全部学历</option>
                <option v-for="e in educations" :key="e">{{ e }}</option>
            </select>
            <button class="btn-primary text-sm" :disabled="loading" @click="search">查询</button>
            <button class="btn-outline text-sm" @click="reset">重置</button>
        </div>
    </div>
    <div class="card">
        <div v-if="error" class="mb-3 px-3 py-2 bg-red-50 text-red-600 text-sm rounded">{{ error }}</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">工号</th>
                    <th class="table-th">姓名</th>
                    <th class="table-th">性别</th>
                    <th class="table-th">部门</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">最高学历</th>
                    <th class="table-th">入职时间</th>
                    <th class="table-th">状态</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading"><td colspan="9" class="table-td text-center text-gray-400">加载中...</td></tr>
                <tr v-else-if="records.length === 0">
                    <td colspan="9" class="table-td text-center text-gray-400">暂无数据</td>
                </tr>
                <tr v-for="(u, idx) in records" :key="u.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-mono">{{ u.empNo }}</td>
                    <td class="table-td font-medium">{{ u.name }}</td>
                    <td class="table-td">{{ u.gender }}</td>
                    <td class="table-td">{{ u.dept || '-' }}</td>
                    <td class="table-td">{{ u.title || '-' }}</td>
                    <td class="table-td">{{ u.education || '-' }}</td>
                    <td class="table-td">{{ u.employDate || '-' }}</td>
                    <td class="table-td">
                        <span v-if="u.status === 1" class="tag bg-success/10 text-success">在职</span>
                        <span v-else class="tag bg-gray-100 text-gray-500">停用</span>
                    </td>
                    <td class="table-td">
                        <span class="text-primary text-sm cursor-pointer hover:text-accent mr-3" @click="openFor(u, 'view')">查看</span>
                        <span class="text-primary text-sm cursor-pointer hover:text-accent mr-3" @click="openFor(u, 'edit')">编辑</span>
                        <span v-if="!isDept" class="text-red-500 text-sm cursor-pointer hover:text-red-600" @click="remove(u)">删除</span>
                    </td>
                </tr>
            </tbody>
        </table>
        <!-- 分页条：总数来自后端 COUNT，每页固定 10 条，页码含省略号（1 … 5 6 7 … 12） -->
        <PaginationBar :total="total" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
    </div>
</template>
