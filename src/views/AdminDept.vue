<script setup>
// @author skye17
// 校级管理端 - 部门管理（部门字典动态维护）
// 规则：仅校级管理员可操作（后端还会校验 operatorId）；
//   改名自动同步教师档案与账号里的部门字段；
//   删除时若仍有教师/账号引用，后端会拒绝并提示先转移人员
// 数据接入后端：GET /api/depts（列表）、POST/PUT/DELETE /api/depts（增删改）
import { onMounted, ref } from 'vue'
import { store } from '../store.js'
import { listDepts, addDept, renameDept, deleteDept, setDeptManager } from '../api/dept.js'
import { listDeptNames } from '../api/dept.js'

const depts = ref([])     // 部门列表（含主键 id，按 sort 升序）
const loading = ref(false)
const error = ref('')
const saving = ref('')    // 正在保存的部门 id（新增时为 'new'，防止连点）
const newName = ref('')   // 新增输入框

const operatorId = () => store.currentUser?.userId || ''

// 拉取部门列表，并同步刷新全站下拉框共用的 store.deptList
async function load() {
    loading.value = true
    error.value = ''
    try {
        depts.value = await listDepts()
        // 名称数组单独拉一次写回全局状态：所有页面的部门下拉/图表立即生效
        store.deptList = await listDeptNames()
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

// 新增部门：非空校验 → 调后端 → 刷新列表并清空输入框
async function handleAdd() {
    const name = newName.value.trim()
    if (!name) { alert('请输入部门名称'); return }
    saving.value = 'new'
    try {
        await addDept(name, operatorId())
        alert('新增部门成功')
        newName.value = ''
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        saving.value = ''
    }
}

// 改名：prompt 输入新名称 → 确认 → 调后端（后端联动更新教师/账号）→ 刷新
async function handleRename(d) {
    const name = prompt(`请输入「${d.name}」的新名称：`, d.name)
    if (name === null) return                  // 取消
    const trimmed = name.trim()
    if (!trimmed) { alert('部门名称不能为空'); return }
    if (trimmed === d.name) return             // 没变化
    if (!confirm(`确定将「${d.name}」改名为「${trimmed}」吗？\n系统会自动同步该部门下所有教师档案和账号。`)) return
    saving.value = d.id
    try {
        await renameDept(d.id, trimmed, operatorId())
        alert('改名成功，教师档案与账号已同步更新')
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        saving.value = ''
    }
}

// 设置部门管理员：prompt 输入现有账号工号 → 确认 → 调后端（原管理员自动降级）→ 刷新
async function handleSetManager(d) {
    const userId = prompt(
        `为「${d.name}」设置部门管理员：\n请输入现有账号工号（该部门原管理员将自动降级为普通教师）：`,
        d.managerUserId || ''
    )
    if (userId === null) return              // 取消
    const trimmed = userId.trim()
    if (!trimmed) { alert('请输入账号工号'); return }
    if (!confirm(`确定将账号「${trimmed}」设为「${d.name}」的部门管理员吗？\n该账号登录后将只查看本部门数据。`)) return
    saving.value = d.id
    try {
        await setDeptManager(d.id, trimmed, operatorId())
        alert('设置成功，该账号重新登录后生效')
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        saving.value = ''
    }
}

// 删除：确认 → 调后端（仍有教师/账号引用会被拒绝）→ 刷新
async function handleDelete(d) {
    if (!confirm(`确定删除部门「${d.name}」吗？\n若该部门下还有教师或账号，系统会拒绝删除。`)) return
    saving.value = d.id
    try {
        await deleteDept(d.id, operatorId())
        alert('删除成功')
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        saving.value = ''
    }
}

onMounted(load)
</script>

<template>
    <!-- 标题与说明已由外层「系统管理」页提供，这里直接进入内容 -->

    <!-- 新增部门 -->
    <div class="card mb-4">
        <div class="flex gap-3 flex-wrap items-center">
            <input v-model="newName" placeholder="输入新部门名称" class="form-input w-64" @keyup.enter="handleAdd">
            <button class="btn-primary text-sm" :disabled="saving === 'new'" @click="handleAdd">
                {{ saving === 'new' ? '新增中...' : '+ 新增部门' }}
            </button>
        </div>
    </div>

    <div class="card">
        <div v-if="error" class="mb-3 px-3 py-2 bg-red-50 text-red-600 text-sm rounded">{{ error }}</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">序号</th>
                    <th class="table-th">部门名称</th>
                    <th class="table-th">部门管理员</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading">
                    <td colspan="4" class="table-td text-center text-gray-400">加载中...</td>
                </tr>
                <tr v-else-if="depts.length === 0">
                    <td colspan="4" class="table-td text-center text-gray-400">暂无数据</td>
                </tr>
                <tr v-for="(d, idx) in depts" :key="d.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 40) + 'ms' }">
                    <td class="table-td text-gray-400">{{ idx + 1 }}</td>
                    <td class="table-td font-medium">{{ d.name }}</td>
                    <td class="table-td">
                        <span v-if="d.managerName" class="tag bg-accent/10 text-accent">{{ d.managerName }}（{{ d.managerUserId }}）</span>
                        <span v-else class="text-gray-300 text-xs">未设置</span>
                    </td>
                    <td class="table-td">
                        <span class="text-primary text-sm cursor-pointer hover:text-accent mr-4" @click="handleSetManager(d)">设置管理员</span>
                        <span class="text-primary text-sm cursor-pointer hover:text-accent mr-4" @click="handleRename(d)">改名</span>
                        <span class="text-danger text-sm cursor-pointer hover:opacity-70" @click="handleDelete(d)">删除</span>
                    </td>
                </tr>
            </tbody>
        </table>
    </div>
</template>
