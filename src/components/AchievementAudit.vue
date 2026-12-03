<script setup>
// @author skye17
// 教科研成果审核列表（部门端 / 校级共用组件）：
//   部门端（role=dept）：只显示本部门教师的成果，可审核本部门成果
//   校级（role=admin）：显示全校成果，可审核任何成果
// 状态流转：待审核 →（审核通过）→ 已审核；待审核 →（驳回）→ 已驳回 → 教师修改后回到待审核
import { computed, onMounted, ref, watch } from 'vue'
import { store } from '../store.js'
import { listAchievements, auditAchievement, rejectAchievement, listFiles, fileDownloadUrl } from '../api/achievement.js'

const props = defineProps({
    role: { type: String, required: true }, // 'dept' | 'admin'
    // 嵌入审核中心时隐藏自带页面标题（标题由审核中心统一提供）
    embedded: { type: Boolean, default: false }
})

const isAdmin = computed(() => props.role === 'admin')
const categories = ['教学成果', '科研成果', '教研成果']

// 筛选条件：状态 / 大类（空 = 全部）
const statusFilter = ref('')
const categoryFilter = ref('')
const list = ref([])
const loading = ref(false)
const savingId = ref(null) // 正在审核的成果主键（防止连点）

const myDept = computed(() => store.currentUser?.dept || '')

// 查询条件变化自动重新拉取
async function load() {
    loading.value = true
    try {
        list.value = await listAchievements({
            operatorId: store.currentUser?.userId,
            dept: isAdmin.value ? undefined : myDept.value,
            status: statusFilter.value,
            category: categoryFilter.value
        })
    } catch (e) {
        alert(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)
watch([statusFilter, categoryFilter], load)

const pendingCount = computed(() => list.value.filter(a => a.status === '待审核').length)

// 审核通过：确认 → 调后端（operatorId 由后端校验角色与部门归属）→ 刷新
async function audit(a) {
    if (!confirm(`确定将「${a.teacherName}」的成果「${a.title}」审核通过吗？`)) return
    savingId.value = a.id
    try {
        await auditAchievement(a.id, store.currentUser.userId)
        await load()
    } catch (e) {
        alert(e.message) // 后端提示：只能审核本部门 / 已审核 等
    } finally {
        savingId.value = null
    }
}

function statusClass(status) {
    if (status === '已审核') return 'bg-success/10 text-success'
    if (status === '已驳回') return 'bg-danger/10 text-danger'
    return 'bg-accent/10 text-accent'
}

// 审核驳回：prompt 填写原因（必填）→ 调后端 → 刷新
async function reject(a) {
    const reason = prompt(`驳回「${a.teacherName}」的成果「${a.title}」，请填写驳回原因：`)
    if (reason === null) return
    if (!reason.trim()) { alert('驳回原因不能为空'); return }
    savingId.value = a.id
    try {
        await rejectAchievement(a.id, reason.trim())
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        savingId.value = null
    }
}

// CSV 单元格转义（含逗号/引号/换行时加引号）
function csvCell(v) {
    v = v ?? ''
    v = String(v)
    return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v
}

// 导出 CSV：导出当前筛选后的全部成果，UTF-8 带 BOM 防 Excel 乱码
function download() {
    const rows = list.value
    if (!rows.length) { alert('暂无可导出的数据'); return }
    const header = isAdmin.value
        ? ['工号', '教师', '部门', '类别', '分类', '细分', '成果名称', '内容', '获得时间', '状态', '资料数']
        : ['工号', '教师', '类别', '分类', '细分', '成果名称', '内容', '获得时间', '状态', '资料数']
    const lines = [header.map(csvCell).join(',')]
    for (const a of rows) {
        const base = [a.empNo, a.teacherName || '', a.category, a.type, a.subType || '', a.title, a.content || '', a.achieveDate || '', a.status, a.fileCount ?? 0]
        if (isAdmin.value) base.splice(2, 0, a.dept || '')
        lines.push(base.map(csvCell).join(','))
    }
    const blob = new Blob(['\ufeff' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' })
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = (isAdmin.value ? '全校' : myDept.value) + '教科研成果.csv'
    a.click()
    URL.revokeObjectURL(a.href)
}

// ---------- 附件查看弹窗（审核端查看/下载 PDF 资料） ----------
const fileModalOpen = ref(false)
const fileList = ref([])
const fileTitle = ref('')
const fileLoading = ref(false)

async function openFiles(a) {
    fileModalOpen.value = true
    fileTitle.value = `「${a.title}」的 PDF 资料`
    fileLoading.value = true
    fileList.value = []
    try {
        fileList.value = await listFiles(a.id, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    } finally {
        fileLoading.value = false
    }
}
</script>

<template>
    <div v-if="!embedded" class="mb-5">
        <h2 class="text-xl font-bold text-primary">{{ isAdmin ? '教科研审核' : '教科研管理' }}</h2>
        <p class="text-gray-500 text-sm mt-1">
            {{ isAdmin ? '审核全校教师填报的教科研成果' : `审核本部门（${myDept}）教师填报的教科研成果` }}
        </p>
    </div>

    <div class="card">
        <!-- 筛选区：状态 / 大类 -->
        <div class="flex flex-wrap items-center gap-3 mb-4">
            <select v-model="statusFilter" class="form-input w-36">
                <option value="">全部状态</option>
                <option value="待审核">待审核</option>
                <option value="已审核">已审核</option>
                <option value="已驳回">已驳回</option>
            </select>
            <select v-model="categoryFilter" class="form-input w-36">
                <option value="">全部类别</option>
                <option v-for="c in categories" :key="c" :value="c">{{ c }}</option>
            </select>
            <span class="text-sm text-gray-500">共 {{ list.length }} 条，待审核 {{ pendingCount }} 条</span>
            <span class="flex-1"></span>
            <button class="btn-outline text-sm" :disabled="loading" @click="download">⬇ 导出</button>
        </div>

        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">教师</th>
                    <th v-if="isAdmin" class="table-th">部门</th>
                    <th class="table-th">类别</th>
                    <th class="table-th">分类</th>
                    <th class="table-th">成果名称</th>
                    <th class="table-th">获得时间</th>
                    <th class="table-th">资料</th>
                    <th class="table-th">状态</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="list.length === 0">
                    <td :colspan="isAdmin ? 9 : 8" class="table-td text-center text-gray-400 py-8">
                        {{ loading ? '加载中...' : '暂无成果记录' }}
                    </td>
                </tr>
                <tr v-for="(a, idx) in list" :key="a.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td">
                        <div class="font-medium">{{ a.teacherName || '-' }}</div>
                        <div class="text-xs text-gray-400">{{ a.empNo }}</div>
                    </td>
                    <td v-if="isAdmin" class="table-td text-gray-500">{{ a.dept || '-' }}</td>
                    <td class="table-td text-gray-500">{{ a.category }}</td>
                    <td class="table-td">
                        <span class="tag bg-primary/10 text-primary">{{ a.type }}</span>
                        <span v-if="a.subType" class="tag bg-gray-100 text-gray-500 ml-1">{{ a.subType }}</span>
                    </td>
                    <td class="table-td">
                        <div>{{ a.title }}</div>
                        <div v-if="a.content" class="text-xs text-gray-400 mt-0.5 truncate max-w-64">{{ a.content }}</div>
                    </td>
                    <td class="table-td text-gray-500">{{ a.achieveDate || '-' }}</td>
                    <td class="table-td">
                        <span class="text-primary text-sm cursor-pointer hover:opacity-70"
                            @click="openFiles(a)">{{ a.fileCount ?? 0 }} 份</span>
                    </td>
                    <td class="table-td">
                        <span class="tag" :class="statusClass(a.status)">{{ a.status }}</span>
                        <div v-if="a.status === '已驳回' && a.auditRemark" class="text-xs text-danger mt-1 max-w-52">
                            原因：{{ a.auditRemark }}
                        </div>
                    </td>
                    <td class="table-td">
                        <template v-if="a.status === '待审核'">
                            <button class="btn-primary !py-1 !px-3 text-xs"
                                :disabled="savingId === a.id" @click="audit(a)">审核通过</button>
                            <button class="btn-outline !py-1 !px-3 text-xs ml-2 text-danger"
                                :disabled="savingId === a.id" @click="reject(a)">驳回</button>
                        </template>
                        <span v-else class="text-gray-300 text-sm">-</span>
                    </td>
                </tr>
            </tbody>
        </table>
    </div>

    <!-- 附件查看弹窗（审核端查看/下载 PDF 资料） -->
    <Transition name="modal">
        <div v-if="fileModalOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[480px] p-6">
                <div class="text-lg font-bold text-primary mb-4">{{ fileTitle }}</div>
                <div v-if="fileLoading" class="text-sm text-gray-400 py-4 text-center">加载中...</div>
                <div v-else-if="fileList.length === 0" class="text-sm text-gray-400 py-4 text-center">暂无资料</div>
                <div v-else class="space-y-2">
                    <div v-for="f in fileList" :key="f.id"
                        class="flex items-center justify-between bg-bg-page px-3 py-2 rounded text-sm">
                        <a :href="fileDownloadUrl(f.id, store.currentUser?.userId)" target="_blank"
                            class="text-primary hover:underline truncate flex-1">📄 {{ f.fileName }}</a>
                        <span class="text-xs text-gray-400 ml-2 shrink-0">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
                    </div>
                </div>
                <div class="flex justify-end mt-6">
                    <button class="btn-outline" @click="fileModalOpen = false">关闭</button>
                </div>
            </div>
        </div>
    </Transition>
</template>
