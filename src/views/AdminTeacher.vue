<script setup>
// @author skye17
// 校级管理端 - 个体画像抽查（对应原 HTML renderAdminTeacher）：全校教师画像检索
// 数据已接入后端 GET /api/teachers（教师信息表 t_teacher，即真实教师档案）
// 改为服务端分页：每页固定 10 条，按姓名/工号关键词 + 部门筛选，避免一次拉全量
import { onMounted, ref } from 'vue'
import { store } from '../store.js'
import { listTeachers } from '../api/teacher.js'
import PaginationBar from '../components/PaginationBar.vue'
import TeacherPortrait from './TeacherPortrait.vue'

const teachers = ref([])    // 当前页教师档案（每页 10 条）
const total = ref(0)        // 总条数（后端 COUNT）
const pages = ref(1)        // 总页数
const loading = ref(false)
const error = ref('')

const keyword = ref('')     // 姓名/工号关键词
const dept = ref('')        // 部门（空串 = 全部）
const pageNum = ref(1)      // 当前页码
const pageSize = 10         // 每页条数（固定 10，与后端默认值一致）

const detailEmpNo = ref('') // 正在弹窗查看画像的教师工号（'' = 弹窗关闭）

// 分页查询：查询条件与页码一起发给后端，返回值直接替换当前页数据
async function load() {
    loading.value = true
    error.value = ''
    try {
        const data = await listTeachers({
            pageNum: pageNum.value,
            pageSize,
            keyword: keyword.value || undefined,
            dept: dept.value || undefined
        })
        teachers.value = data.records || []
        total.value = data.total || 0
        pages.value = data.pages || 1
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

// 查询 / 重置：条件变化后从第 1 页重新查（原页码可能已越界）
function search() {
    pageNum.value = 1
    load()
}

function reset() {
    keyword.value = ''
    dept.value = ''
    search()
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
            <h2 class="text-xl font-bold text-primary">个体画像抽查</h2>
            <p class="text-gray-500 text-sm mt-1">全校教师画像检索（每页 10 人）</p>
        </div>
    </div>

    <!-- 搜索区：输入姓名/工号或选择部门后点“查询”，条件与页码一起发给后端 -->
    <div class="card mb-4">
        <div class="flex gap-3 flex-wrap">
            <input v-model="keyword" placeholder="搜索姓名/工号" class="form-input w-48" @keyup.enter="search">
            <select v-model="dept" class="form-input w-40">
                <option value="">全部部门</option>
                <option v-for="d in store.deptList" :key="d">{{ d }}</option>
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
                    <th class="table-th">部门</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">综合得分</th>
                    <th class="table-th">等级</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading">
                    <td colspan="7" class="table-td text-center text-gray-400">加载中...</td>
                </tr>
                <tr v-else-if="teachers.length === 0">
                    <td colspan="7" class="table-td text-center text-gray-400">暂无数据</td>
                </tr>
                <tr v-for="(u, idx) in teachers" :key="u.empNo" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td">{{ u.empNo }}</td>
                    <td class="table-td font-medium">{{ u.name }}</td>
                    <td class="table-td">{{ u.dept }}</td>
                    <td class="table-td">{{ u.title || '-' }}</td>
                    <td class="table-td text-primary font-medium">-</td>
                    <td class="table-td">-</td>
                    <td class="table-td text-primary text-sm cursor-pointer hover:text-accent"
                        @click="detailEmpNo = u.empNo">查看详情</td>
                </tr>
            </tbody>
        </table>
        <!-- 分页条：页码含省略号，上一页 / 下一页之间的页可直接点击 -->
        <PaginationBar :total="total" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
    </div>

    <!-- 教师画像弹窗：点“查看详情”后把该教师工号传给画像页，弹窗内展示完整画像 -->
    <Transition name="modal">
        <div v-if="detailEmpNo" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel relative bg-bg-page rounded-lg w-[1200px] max-w-[94vw] max-h-[92vh] overflow-y-auto p-6">
                <!-- 关闭按钮：退出弹窗，恢复抽查列表 -->
                <div class="absolute right-5 top-4 text-gray-400 hover:text-accent cursor-pointer text-lg leading-none z-10"
                    @click="detailEmpNo = ''">✕</div>
                <TeacherPortrait :emp-no="detailEmpNo" />
            </div>
        </div>
    </Transition>
</template>
