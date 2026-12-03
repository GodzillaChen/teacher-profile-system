<script setup>
// @author skye17
// 校级管理端 - 账号与权限管理（合并版：原"账号管理 + 权限管理"两个页面合一）
// 功能：新增账号 / 三级权限统计 / 角色修改 / 启用停用
// 三级权限规则：校级 → 部门管理者 → 青年教师
//   只有校级管理员能设置下面两级账号的角色与启停状态；
//   校级账号本身不可在此修改（列表只读展示，接口同样会拦截）
// 数据接入后端：GET /api/users、POST /api/users、PUT /api/users/{userId}/role|status
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { store } from '../store.js'
import { listUsers, updateUserRole, updateUserStatus } from '../api/user.js'
import { roleNameMap } from '../data/constants.js'
import PaginationBar from '../components/PaginationBar.vue'

const userList = ref([])    // 全部账号（后端已脱敏，不含密码）
const loading = ref(false)  // 请求中标记
const error = ref('')       // 错误提示
const saving = ref('')      // 正在保存的工号（防止同一行连点）

// ---------- 查询条件（前端过滤，账号总量小） ----------
const draft = reactive({ keyword: '', role: '', dept: '' })
const applied = reactive({ keyword: '', role: '', dept: '' })

const pageNum = ref(1)      // 当前页码
const pageSize = 10         // 每页固定 10 条

// ---------- 三级账号统计卡片 ----------
const adminCount = computed(() => userList.value.filter(u => u.role === 'admin').length)
const deptCount = computed(() => userList.value.filter(u => u.role === 'dept').length)
const teacherCount = computed(() => userList.value.filter(u => u.role === 'teacher').length)

// 按已生效的条件过滤；工号/姓名统一转小写做不区分大小写的匹配
const filtered = computed(() => {
    const kw = applied.keyword.trim().toLowerCase()
    return userList.value.filter(u => {
        const hitKeyword = !kw ||
            (u.userId || '').toLowerCase().includes(kw) ||
            (u.name || '').toLowerCase().includes(kw)
        const hitRole = !applied.role || u.role === applied.role
        const hitDept = !applied.dept || u.dept === applied.dept
        return hitKeyword && hitRole && hitDept
    })
})

const pages = computed(() => Math.max(1, Math.ceil(filtered.value.length / pageSize)))
// 当前页数据：从过滤结果中切片
const pageRows = computed(() => filtered.value.slice((pageNum.value - 1) * pageSize, pageNum.value * pageSize))

// 条件变化后若当前页越界（如只剩 1 页），自动回退到最后一页
watch(filtered, () => {
    if (pageNum.value > pages.value) pageNum.value = pages.value
})

// 查询账号列表
async function load() {
    loading.value = true
    error.value = ''
    try {
        userList.value = await listUsers()
        pageNum.value = 1
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

// 点"查询"：把输入条件生效，并回到第 1 页
function search() {
    Object.assign(applied, {
        keyword: draft.keyword,
        role: draft.role,
        dept: draft.dept
    })
    pageNum.value = 1
}

// 点"重置"：清空输入与已生效条件
function reset() {
    Object.assign(draft, { keyword: '', role: '', dept: '' })
    Object.assign(applied, { keyword: '', role: '', dept: '' })
    pageNum.value = 1
}

// 翻页
function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
}

// ---------- 权限操作（仅校级账号可执行；页面只对下面两级开放操作入口） ----------
// 操作人就是当前登录的校级管理员，后端会再校验一次（前端校验防误点，后端校验防越权）
const operatorId = computed(() => store.currentUser?.userId || '')

// 修改角色：下拉框变更 → 确认 → 调后端 → 刷新列表
async function changeRole(u, role) {
    if (u.role === role) return
    const from = roleNameMap[u.role]
    const to = roleNameMap[role]
    if (!confirm(`确定将「${u.name}（${u.userId}）」的角色由「${from}」改为「${to}」吗？\n改完后该账号下次登录生效。`)) return
    saving.value = u.userId
    try {
        await updateUserRole(u.userId, role, operatorId.value)
        alert('角色修改成功')
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        saving.value = ''
    }
}

// 启用 / 停用：确认 → 调后端 → 刷新列表
async function toggleStatus(u) {
    const next = u.status === 1 ? 0 : 1
    const tip = next === 0
        ? `确定停用「${u.name}（${u.userId}）」吗？停用后该账号无法登录。`
        : `确定启用「${u.name}（${u.userId}）」吗？`
    if (!confirm(tip)) return
    saving.value = u.userId
    try {
        await updateUserStatus(u.userId, next, operatorId.value)
        alert(next === 0 ? '已停用' : '已启用')
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        saving.value = ''
    }
}

// 新增账号成功后 userListVersion +1，自动刷新列表（与教师列表同一套解耦模式）
watch(() => store.userListVersion, load)

// 首次进入页面自动加载
onMounted(load)
</script>

<template>
    <!-- 标题与「+ 新增账号」按钮已由外层「系统管理」页提供，这里直接进入内容 -->
    <!-- 三级权限概览：校级只读展示，下面两级是可管理范围 -->
    <div class="grid grid-cols-3 gap-4 mb-4">
        <div class="card !p-4 flex items-center justify-between animate-pop" style="animation-delay: 0ms">
            <div>
                <div class="text-sm text-gray-500">校级管理者</div>
                <div class="text-2xl font-bold text-primary mt-1">{{ adminCount }} 人</div>
            </div>
            <span class="tag bg-primary/10 text-primary">系统固定，不可在此修改</span>
        </div>
        <div class="card !p-4 flex items-center justify-between animate-pop" style="animation-delay: 60ms">
            <div>
                <div class="text-sm text-gray-500">部门管理者</div>
                <div class="text-2xl font-bold text-accent mt-1">{{ deptCount }} 人</div>
            </div>
            <span class="tag bg-accent/10 text-accent">可由校级设置</span>
        </div>
        <div class="card !p-4 flex items-center justify-between animate-pop" style="animation-delay: 120ms">
            <div>
                <div class="text-sm text-gray-500">青年教师</div>
                <div class="text-2xl font-bold text-success mt-1">{{ teacherCount }} 人</div>
            </div>
            <span class="tag bg-success/10 text-success">可由校级设置</span>
        </div>
    </div>

    <!-- 搜索区：点查询才生效，回车等同点击查询 -->
    <div class="card mb-4">
        <div class="flex gap-3 flex-wrap">
            <input v-model="draft.keyword" placeholder="搜索工号/姓名" class="form-input w-48" @keyup.enter="search">
            <select v-model="draft.role" class="form-input w-36">
                <option value="">全部角色</option>
                <option value="admin">{{ roleNameMap.admin }}</option>
                <option value="dept">{{ roleNameMap.dept }}</option>
                <option value="teacher">{{ roleNameMap.teacher }}</option>
            </select>
            <select v-model="draft.dept" class="form-input w-36">
                <option value="">全部部门</option>
                <option v-for="d in store.deptList" :key="d">{{ d }}</option>
            </select>
            <button class="btn-primary text-sm" :disabled="loading" @click="search">查询</button>
            <button class="btn-outline text-sm" @click="reset">重置</button>
        </div>
    </div>

    <div class="card">
        <!-- 加载中 / 出错提示 -->
        <div v-if="error" class="mb-3 px-3 py-2 bg-red-50 text-red-600 text-sm rounded">{{ error }}</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">工号</th>
                    <th class="table-th">姓名</th>
                    <th class="table-th">所属部门</th>
                    <th class="table-th">角色权限</th>
                    <th class="table-th">账号状态</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading">
                    <td colspan="6" class="table-td text-center text-gray-400">加载中...</td>
                </tr>
                <tr v-else-if="pageRows.length === 0">
                    <td colspan="6" class="table-td text-center text-gray-400">暂无数据</td>
                </tr>
                <tr v-for="(u, idx) in pageRows" :key="u.userId" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-mono">{{ u.userId }}</td>
                    <td class="table-td font-medium">{{ u.name }}</td>
                    <td class="table-td">{{ u.dept }}</td>
                    <td class="table-td">
                        <!-- 校级账号：只读标签；下面两级：角色下拉（change 后弹确认框，确认才提交） -->
                        <span v-if="u.role === 'admin'" class="tag bg-primary/10 text-primary">{{ roleNameMap.admin }}</span>
                        <select v-else class="form-input !py-1 !px-2 text-sm w-32" :value="u.role"
                            :disabled="saving === u.userId" @change="changeRole(u, $event.target.value)">
                            <option value="dept">{{ roleNameMap.dept }}</option>
                            <option value="teacher">{{ roleNameMap.teacher }}</option>
                        </select>
                    </td>
                    <td class="table-td">
                        <span v-if="u.status === 1" class="tag bg-success/10 text-success">正常</span>
                        <span v-else class="tag bg-gray-100 text-gray-500">停用</span>
                    </td>
                    <td class="table-td">
                        <!-- 校级账号不可停用；下面两级显示 停用/启用 按钮 -->
                        <span v-if="u.role === 'admin'" class="text-gray-300 text-sm">-</span>
                        <button v-else class="btn-outline !py-1 !px-3 text-xs"
                            :class="u.status === 1 ? '!text-danger !border-danger/40' : '!text-success !border-success/40'"
                            :disabled="saving === u.userId" @click="toggleStatus(u)">
                            {{ saving === u.userId ? '处理中...' : (u.status === 1 ? '停用' : '启用') }}
                        </button>
                    </td>
                </tr>
            </tbody>
        </table>
        <!-- 分页条：总数取过滤后的条数 -->
        <PaginationBar :total="filtered.length" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
    </div>
</template>
