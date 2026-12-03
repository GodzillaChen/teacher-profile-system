<script setup>
// @author skye17
// 操作日志（校级管理员）：查看系统全部接口操作，支持按操作人、操作类型、结果和日期筛选
// 数据由后端 OperationLogFilter 自动记录，本页只做查询和详情展示
import { onMounted, reactive, ref } from 'vue'
import { listOperationLogs, listLogActions } from '../api/log.js'
import PaginationBar from '../components/PaginationBar.vue'

const filters = reactive({ userId: '', action: '', result: '', startDate: '', endDate: '' })
const logs = ref([])
const total = ref(0)
const pages = ref(1)
const pageNum = ref(1)
const pageSize = 15
const loading = ref(false)
const error = ref('')
const actions = ref([])
const detail = ref(null)

const roleMap = { teacher: '青年教师', dept: '部门管理者', admin: '校级管理员' }

async function load() {
    loading.value = true
    error.value = ''
    try {
        const data = await listOperationLogs({ pageNum: pageNum.value, pageSize, ...filters })
        logs.value = data.records || []
        total.value = data.total || 0
        pages.value = data.pages || 1
    } catch (e) {
        error.value = e.message
        logs.value = []
    } finally {
        loading.value = false
    }
}

function search() {
    pageNum.value = 1
    load()
}

function reset() {
    Object.assign(filters, { userId: '', action: '', result: '', startDate: '', endDate: '' })
    search()
}

function goPage(p) {
    pageNum.value = p
    load()
}

function formatTime(t) {
    return t ? t.replace('T', ' ').slice(0, 19) : '-'
}

function roleName(r) {
    return roleMap[r] || r || '-'
}

onMounted(async () => {
    try {
        actions.value = await listLogActions()
    } catch (e) {
        // 下拉项加载失败不影响日志列表
    }
    load()
})
</script>

<template>
    <div>
        <div class="mb-4">
            <div class="text-xl font-bold text-primary">操作日志</div>
            <div class="text-sm text-gray-500 mt-1">记录系统全部接口操作，可按操作人、操作类型、结果和日期查询。</div>
        </div>

        <!-- 筛选区 -->
        <div class="card mb-4">
            <div class="flex flex-wrap items-center gap-3">
                <input v-model="filters.userId" placeholder="操作人姓名/工号" class="form-input w-44" @keyup.enter="search">
                <select v-model="filters.action" class="form-input w-48">
                    <option value="">全部操作类型</option>
                    <option v-for="a in actions" :key="a" :value="a">{{ a }}</option>
                </select>
                <select v-model="filters.result" class="form-input w-32">
                    <option value="">全部结果</option>
                    <option value="成功">成功</option>
                    <option value="失败">失败</option>
                </select>
                <input v-model="filters.startDate" type="date" class="form-input w-40">
                <span class="text-gray-400 text-sm">至</span>
                <input v-model="filters.endDate" type="date" class="form-input w-40">
                <button class="btn-primary text-sm" :disabled="loading" @click="search">查询</button>
                <button class="btn-outline text-sm" @click="reset">重置</button>
            </div>
        </div>

        <div class="card">
            <div v-if="error" class="mb-3 text-sm text-red-500">{{ error }}</div>
            <div class="overflow-x-auto">
                <table class="w-full">
                    <thead>
                        <tr class="border-b border-border-light">
                            <th class="table-th">操作时间</th>
                            <th class="table-th">操作人</th>
                            <th class="table-th">角色</th>
                            <th class="table-th">部门</th>
                            <th class="table-th">操作</th>
                            <th class="table-th">请求</th>
                            <th class="table-th">结果</th>
                            <th class="table-th">耗时</th>
                            <th class="table-th">IP</th>
                            <th class="table-th">详情</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-if="loading">
                            <td colspan="10" class="table-td text-center text-gray-400">加载中...</td>
                        </tr>
                        <tr v-else-if="logs.length === 0">
                            <td colspan="10" class="table-td text-center text-gray-400">暂无操作日志</td>
                        </tr>
                        <template v-else>
                            <tr v-for="row in logs" :key="row.id" class="table-row">
                                <td class="table-td whitespace-nowrap">{{ formatTime(row.createTime) }}</td>
                                <td class="table-td">
                                    <div class="font-medium">{{ row.userName || '-' }}</div>
                                    <div class="text-xs text-gray-400">{{ row.userId || '-' }}</div>
                                </td>
                                <td class="table-td">{{ roleName(row.role) }}</td>
                                <td class="table-td">{{ row.dept || '-' }}</td>
                                <td class="table-td font-medium">{{ row.action }}</td>
                                <td class="table-td">
                                    <span class="text-xs text-gray-500">{{ row.method }}</span>
                                    <div class="text-xs text-gray-400 break-all max-w-[220px]">{{ row.uri }}</div>
                                </td>
                                <td class="table-td">
                                    <span class="px-2 py-0.5 rounded text-xs"
                                        :class="row.result === '成功' ? 'bg-emerald-50 text-emerald-600' : 'bg-red-50 text-red-500'">
                                        {{ row.result }}
                                    </span>
                                </td>
                                <td class="table-td whitespace-nowrap">{{ row.durationMs ?? 0 }} ms</td>
                                <td class="table-td whitespace-nowrap text-xs text-gray-500">{{ row.ip || '-' }}</td>
                                <td class="table-td text-primary text-sm cursor-pointer hover:text-accent" @click="detail = row">
                                    查看
                                </td>
                            </tr>
                        </template>
                    </tbody>
                </table>
            </div>
            <PaginationBar :total="total" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
        </div>

        <!-- 详情弹窗：参数与失败原因可能较长，单独滚动展示 -->
        <div v-if="detail" class="fixed inset-0 bg-black/40 z-50 flex items-center justify-center p-4"
            @click.self="detail = null">
            <div class="bg-white rounded-lg w-[680px] max-h-[80vh] overflow-y-auto p-6 shadow-xl">
                <div class="flex items-center justify-between mb-4">
                    <div class="text-lg font-bold text-primary">操作详情</div>
                    <button class="text-gray-400 hover:text-gray-600 text-xl leading-none" @click="detail = null">×</button>
                </div>
                <div class="space-y-3 text-sm">
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">操作时间</span><span>{{ formatTime(detail.createTime) }}</span></div>
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">操作人</span><span>{{ detail.userName || '-' }}（{{ detail.userId || '-' }}）</span></div>
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">角色/部门</span><span>{{ roleName(detail.role) }} / {{ detail.dept || '-' }}</span></div>
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">操作名称</span><span class="font-medium">{{ detail.action }}</span></div>
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">请求</span><span class="break-all">{{ detail.method }} {{ detail.uri }}</span></div>
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">结果</span><span>{{ detail.result }}</span></div>
                    <div class="flex gap-2"><span class="text-gray-500 w-20 flex-shrink-0">耗时/IP</span><span>{{ detail.durationMs }} ms / {{ detail.ip || '-' }}</span></div>
                    <div>
                        <div class="text-gray-500 mb-1">请求参数（密码、令牌已脱敏）</div>
                        <pre class="bg-bg-page p-3 rounded text-xs whitespace-pre-wrap break-all">{{ detail.params || '无' }}</pre>
                    </div>
                    <div v-if="detail.message">
                        <div class="text-gray-500 mb-1">失败原因</div>
                        <div class="text-red-500">{{ detail.message }}</div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>
