<script setup>
// @author skye17
// 历史档案（仅校级与部门级可见，教师端菜单已移除）
// 校级：全校教师档案汇总；部门级：本部门教师档案汇总
// 数据源：GET /api/dept/stats（dept 为空 = 全校），含每位教师的综合得分与等级
// 操作：查看画像（复用 TeacherPortrait 弹窗）+ 导出 CSV 下载
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { getDeptStats } from '../api/dept.js'
import PaginationBar from '../components/PaginationBar.vue'
import TeacherPortrait from './TeacherPortrait.vue'

const stats = ref(null)
const loading = ref(false)
const error = ref('')
const keyword = ref('')     // 姓名/工号关键词（前端过滤）
const detailEmpNo = ref('') // 正在弹窗查看画像的教师工号

const pageNum = ref(1)
const pageSize = 10

const isAdmin = computed(() => store.currentUser?.role === 'admin')
const myDept = () => store.currentUser?.dept || ''
const scopeName = computed(() => (isAdmin.value ? '全校' : myDept()))

// 数据范围：校级 = 全部教师；部门级 = 本部门教师（后端按 dept 参数过滤）
async function load() {
    loading.value = true
    error.value = ''
    try {
        stats.value = await getDeptStats(isAdmin.value ? '' : myDept())
        pageNum.value = 1
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

// 按关键词过滤后的档案列表
const rows = computed(() => {
    const list = stats.value?.teachers || []
    const kw = keyword.value.trim().toLowerCase()
    if (!kw) return list
    return list.filter(t =>
        (t.name || '').toLowerCase().includes(kw) || (t.empNo || '').toLowerCase().includes(kw))
})

const pages = computed(() => Math.max(1, Math.ceil(rows.value.length / pageSize)))
const pageRows = computed(() => rows.value.slice((pageNum.value - 1) * pageSize, pageNum.value * pageSize))

// 查询：关键词变化后回第 1 页
function search() {
    pageNum.value = 1
}

function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
}

// 等级 → 颜色
const levelCls = l => (l === '优秀' ? 'text-success' : l === '待提升' ? 'text-danger' : 'text-primary')

// CSV 单元格转义（含逗号/引号/换行时加引号）
function csvCell(v) {
    v = v ?? ''
    v = String(v)
    return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v
}

// 导出 CSV：导出当前筛选后的全部档案（不受分页影响），UTF-8 带 BOM 防 Excel 乱码
function download() {
    const list = rows.value
    if (!list.length) { alert('暂无可导出的数据'); return }
    const header = ['工号', '姓名', '所属部门', '职称', '教龄', '最高学历', '综合得分', '等级']
    const lines = [header.map(csvCell).join(',')]
    for (const t of list) {
        lines.push([
            t.empNo, t.name, t.dept, t.title, t.teachYears != null ? t.teachYears + '年' : '',
            t.education, t.total ?? '', t.level
        ].map(csvCell).join(','))
    }
    const blob = new Blob(['\ufeff' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' })
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = scopeName.value + '教师历史档案.csv'
    a.click()
    URL.revokeObjectURL(a.href)
}

onMounted(load)
</script>

<template>
    <div class="mb-5 flex justify-between items-center">
        <div>
            <h2 class="text-xl font-bold text-primary">历史档案</h2>
            <p class="text-gray-500 text-sm mt-1">{{ scopeName }}教师档案汇总 · 2025-2026学年 第二学期（每页 10 人）</p>
        </div>
        <button class="btn-primary" :disabled="loading" @click="download">⬇ 下载档案</button>
    </div>

    <!-- 搜索区 -->
    <div class="card mb-4">
        <div class="flex gap-3 flex-wrap">
            <input v-model="keyword" placeholder="搜索姓名/工号" class="form-input w-48" @keyup.enter="search">
            <button class="btn-primary text-sm" :disabled="loading" @click="search">查询</button>
            <button class="btn-outline text-sm" @click="keyword = ''; search()">重置</button>
        </div>
    </div>

    <div class="card">
        <div v-if="error" class="mb-3 px-3 py-2 bg-red-50 text-red-600 text-sm rounded">{{ error }}</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">工号</th>
                    <th class="table-th">姓名</th>
                    <th v-if="isAdmin" class="table-th">所属部门</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">教龄</th>
                    <th class="table-th">综合得分</th>
                    <th class="table-th">等级</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading">
                    <td :colspan="isAdmin ? 8 : 7" class="table-td text-center text-gray-400">加载中...</td>
                </tr>
                <tr v-else-if="pageRows.length === 0">
                    <td :colspan="isAdmin ? 8 : 7" class="table-td text-center text-gray-400">暂无数据</td>
                </tr>
                <tr v-for="(t, idx) in pageRows" :key="t.empNo" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-mono">{{ t.empNo }}</td>
                    <td class="table-td font-medium">{{ t.name }}</td>
                    <td v-if="isAdmin" class="table-td">{{ t.dept }}</td>
                    <td class="table-td">{{ t.title || '-' }}</td>
                    <td class="table-td">{{ t.teachYears != null ? t.teachYears + ' 年' : '-' }}</td>
                    <td class="table-td font-medium" :class="levelCls(t.level)">{{ t.total ?? '-' }}</td>
                    <td class="table-td" :class="levelCls(t.level)">{{ t.level || '-' }}</td>
                    <td class="table-td text-primary text-sm cursor-pointer hover:text-accent"
                        @click="detailEmpNo = t.empNo">查看画像</td>
                </tr>
            </tbody>
        </table>
        <PaginationBar :total="rows.length" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
    </div>

    <!-- 教师画像弹窗：点"查看画像"打开该教师的完整档案（与个体画像抽查同一套） -->
    <Transition name="modal">
        <div v-if="detailEmpNo" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel relative bg-bg-page rounded-lg w-[1200px] max-w-[94vw] max-h-[92vh] overflow-y-auto p-6">
                <div class="absolute right-5 top-4 text-gray-400 hover:text-accent cursor-pointer text-lg leading-none z-10"
                    @click="detailEmpNo = ''">✕</div>
                <TeacherPortrait :emp-no="detailEmpNo" />
            </div>
        </div>
    </Transition>
</template>
