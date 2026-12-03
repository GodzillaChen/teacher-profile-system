<script setup>
// @author skye17
// 继续教育记录审核（部门端 / 校级共用组件）
//   部门端（role=dept，二级权限）：只看/审本部门教师的上报记录
//   校级（role=admin）：看全校
// 审核通过后，该记录学时会自动计入教师的继续教育学时统计
import { computed, onMounted, ref, watch } from 'vue'
import { store } from '../store.js'
import { listEduRecords, auditEduRecord, rejectEduRecord, listEduFiles, eduFileDownloadUrl } from '../api/eduRecord.js'

const props = defineProps({
    role: { type: String, required: true }, // 'dept' | 'admin'
    // 嵌入审核中心时隐藏自带页面标题
    embedded: { type: Boolean, default: false }
})

const isAdmin = computed(() => props.role === 'admin')
const statusFilter = ref('')
const list = ref([])
const loading = ref(false)
const savingId = ref(null)

const myDept = computed(() => store.currentUser?.dept || '')

async function load() {
    loading.value = true
    try {
        list.value = await listEduRecords({
            operatorId: store.currentUser?.userId,
            dept: isAdmin.value ? undefined : myDept.value,
            status: statusFilter.value
        })
    } catch (e) {
        alert(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)
watch(statusFilter, load)

const pendingCount = computed(() => list.value.filter(r => r.status === '待审核').length)

async function audit(r) {
    if (!confirm(`确定通过「${r.teacherName}」的继续教育记录「${r.content}」（${r.hours} 学时）吗？`)) return
    savingId.value = r.id
    try {
        await auditEduRecord(r.id, store.currentUser.userId)
        await load()
    } catch (e) {
        alert(e.message)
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
async function reject(r) {
    const reason = prompt(`驳回「${r.teacherName}」的继续教育记录「${r.content}」，请填写驳回原因：`)
    if (reason === null) return
    if (!reason.trim()) { alert('驳回原因不能为空'); return }
    savingId.value = r.id
    try {
        await rejectEduRecord(r.id, reason.trim())
        await load()
    } catch (e) {
        alert(e.message)
    } finally {
        savingId.value = null
    }
}

// 资料查看弹窗
const fileModalOpen = ref(false)
const fileList = ref([])
const fileTitle = ref('')
const fileLoading = ref(false)

async function openFiles(r) {
    fileModalOpen.value = true
    fileTitle.value = `「${r.content}」的 PDF 证明材料`
    fileLoading.value = true
    fileList.value = []
    try {
        fileList.value = await listEduFiles(r.id, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    } finally {
        fileLoading.value = false
    }
}
</script>

<template>
    <div v-if="!embedded" class="mb-5">
        <h2 class="text-xl font-bold text-primary">{{ isAdmin ? '继续教育审核' : '继续教育审核' }}</h2>
        <p class="text-gray-500 text-sm mt-1">
            {{ isAdmin ? '审核全校教师上报的继续教育学习记录' : `审核本部门（${myDept}）教师上报的继续教育学习记录` }}
        </p>
    </div>

    <div class="card">
        <div class="flex flex-wrap items-center gap-3 mb-4">
            <select v-model="statusFilter" class="form-input w-36">
                <option value="">全部状态</option>
                <option value="待审核">待审核</option>
                <option value="已审核">已审核</option>
                <option value="已驳回">已驳回</option>
            </select>
            <span class="text-sm text-gray-500">共 {{ list.length }} 条，待审核 {{ pendingCount }} 条</span>
            <span class="text-xs text-gray-400">审核通过后自动计入教师继续教育学时</span>
        </div>

        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">教师</th>
                    <th v-if="isAdmin" class="table-th">部门</th>
                    <th class="table-th">学习内容</th>
                    <th class="table-th">平台/单位/机构</th>
                    <th class="table-th">学时</th>
                    <th class="table-th">专业/公共</th>
                    <th class="table-th">线上/线下</th>
                    <th class="table-th">资料</th>
                    <th class="table-th">状态</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="list.length === 0">
                    <td :colspan="isAdmin ? 10 : 9" class="table-td text-center text-gray-400 py-8">
                        {{ loading ? '加载中...' : '暂无上报记录' }}
                    </td>
                </tr>
                <tr v-for="(r, idx) in list" :key="r.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td">
                        <div class="font-medium">{{ r.teacherName || '-' }}</div>
                        <div class="text-xs text-gray-400">{{ r.empNo }}</div>
                    </td>
                    <td v-if="isAdmin" class="table-td text-gray-500">{{ r.dept || '-' }}</td>
                    <td class="table-td">{{ r.content }}</td>
                    <td class="table-td text-gray-500">{{ r.platform }}</td>
                    <td class="table-td font-medium text-primary">{{ r.hours }} 学时</td>
                    <td class="table-td"><span class="tag bg-primary/10 text-primary">{{ r.hourType }}</span></td>
                    <td class="table-td text-gray-500">{{ r.mode }}</td>
                    <td class="table-td">
                        <span class="text-primary text-sm cursor-pointer hover:opacity-70"
                            @click="openFiles(r)">{{ r.fileCount ?? 0 }} 份</span>
                    </td>
                    <td class="table-td">
                        <span class="tag" :class="statusClass(r.status)">{{ r.status }}</span>
                        <div v-if="r.status === '已驳回' && r.auditRemark" class="text-xs text-danger mt-1 max-w-48">
                            原因：{{ r.auditRemark }}
                        </div>
                    </td>
                    <td class="table-td">
                        <template v-if="r.status === '待审核'">
                            <button class="btn-primary !py-1 !px-3 text-xs"
                                :disabled="savingId === r.id" @click="audit(r)">审核通过</button>
                            <button class="btn-outline !py-1 !px-3 text-xs ml-2 text-danger"
                                :disabled="savingId === r.id" @click="reject(r)">驳回</button>
                        </template>
                        <span v-else class="text-gray-300 text-sm">-</span>
                    </td>
                </tr>
            </tbody>
        </table>
    </div>

    <Transition name="modal">
        <div v-if="fileModalOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[480px] p-6">
                <div class="text-lg font-bold text-primary mb-4">{{ fileTitle }}</div>
                <div v-if="fileLoading" class="text-sm text-gray-400 py-4 text-center">加载中...</div>
                <div v-else-if="fileList.length === 0" class="text-sm text-gray-400 py-4 text-center">暂无资料</div>
                <div v-else class="space-y-2">
                    <div v-for="f in fileList" :key="f.id"
                        class="flex items-center justify-between bg-bg-page px-3 py-2 rounded text-sm">
                        <a :href="eduFileDownloadUrl(f.id, store.currentUser?.userId)" target="_blank"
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
