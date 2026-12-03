<script setup>
// @author skye17
// 部门管理端 - 教师画像查询（真实数据版）
// 数据接入后端 GET /api/teachers：固定按当前部门管理员所属部门过滤（dept 参数），
// 每页 10 条；点"查看详情"弹出该教师的完整画像（与校级"个体画像抽查"同一套弹窗）
import { onMounted, ref } from 'vue'
import { store } from '../store.js'
import { listTeachers } from '../api/teacher.js'
import PaginationBar from '../components/PaginationBar.vue'
import TeacherPortrait from './TeacherPortrait.vue'

const records = ref([])     // 当前页教师（本部门）
const total = ref(0)        // 本部门教师总数
const pages = ref(1)        // 总页数
const loading = ref(false)
const error = ref('')

const keyword = ref('')     // 姓名/工号关键词
const pageNum = ref(1)      // 当前页码
const pageSize = 10         // 每页固定 10 条

const detailEmpNo = ref('') // 正在弹窗查看画像的教师工号（'' = 弹窗关闭）

// 部门管理员的所属部门：登录账号的 dept 字段即本部门（后端同样按参数过滤，不依赖前端）
const myDept = () => store.currentUser?.dept || ''

// 分页查询：部门固定为本部门，关键词与页码一起发给后端
async function load() {
    loading.value = true
    error.value = ''
    try {
        const data = await listTeachers({
            pageNum: pageNum.value,
            pageSize,
            keyword: keyword.value || undefined,
            dept: myDept() || undefined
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

// 查询：条件变化后从第 1 页重新查
function search() {
    pageNum.value = 1
    load()
}

// 翻页
function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
    load()
}

onMounted(load)
</script>

<template>
    <div class="mb-5 flex justify-between items-center">
        <div>
            <h2 class="text-xl font-bold text-primary">教师画像查询</h2>
            <p class="text-gray-500 text-sm mt-1">{{ myDept() }} · 本部门青年教师画像（每页 10 人）</p>
        </div>
        <input v-model="keyword" placeholder="搜索姓名/工号" class="form-input w-48" @keyup.enter="search">
    </div>
    <div class="card">
        <div v-if="error" class="mb-3 px-3 py-2 bg-red-50 text-red-600 text-sm rounded">{{ error }}</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">工号</th>
                    <th class="table-th">姓名</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">教龄</th>
                    <th class="table-th">学历</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading">
                    <td colspan="6" class="table-td text-center text-gray-400">加载中...</td>
                </tr>
                <tr v-else-if="records.length === 0">
                    <td colspan="6" class="table-td text-center text-gray-400">暂无数据</td>
                </tr>
                <tr v-for="(t, idx) in records" :key="t.empNo" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-mono">{{ t.empNo }}</td>
                    <td class="table-td font-medium">{{ t.name }}</td>
                    <td class="table-td">{{ t.title || '-' }}</td>
                    <td class="table-td">{{ t.teachYears != null ? t.teachYears + ' 年' : '-' }}</td>
                    <td class="table-td">{{ t.education || '-' }}</td>
                    <td class="table-td text-primary text-sm cursor-pointer hover:text-accent"
                        @click="detailEmpNo = t.empNo">查看详情</td>
                </tr>
            </tbody>
        </table>
        <PaginationBar :total="total" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
    </div>

    <!-- 教师画像弹窗：点"查看详情"后把工号传给画像页，弹窗内展示完整画像（与校级抽查同一套） -->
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
