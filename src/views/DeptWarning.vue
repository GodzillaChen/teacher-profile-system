<script setup>
// @author skye17
// 部门管理端 - 预警人员清单（真实数据版）
// 数据源：GET /api/dept/stats?dept=本部门 的 warnTeachers（后端按综合分/维度得分判定预警）
// 等级：重度（任一维度<60）→ 中度（任一维度60~70）→ 轻度（综合分70~75）
import { computed, onMounted, ref, watch } from 'vue'
import { store } from '../store.js'
import { getDeptStats } from '../api/dept.js'
import PaginationBar from '../components/PaginationBar.vue'

const stats = ref(null)   // 部门聚合数据
const loading = ref(false)
const error = ref('')

const pageNum = ref(1)
const pageSize = 10

const myDept = () => store.currentUser?.dept || ''

// 等级 → 文案与颜色（与后端 level 标识对应）
const levelMap = {
    heavy: { text: '重度预警', cls: 'bg-danger/10 text-danger' },
    medium: { text: '中度预警', cls: 'bg-warning/10 text-warning' },
    light: { text: '轻度预警', cls: 'bg-accent/10 text-accent' }
}

const warnList = computed(() => stats.value?.warnTeachers || [])
const pages = computed(() => Math.max(1, Math.ceil(warnList.value.length / pageSize)))
const pageRows = computed(() => warnList.value.slice((pageNum.value - 1) * pageSize, pageNum.value * pageSize))

// 翻页后若越界自动回退
watch(pages, p => { if (pageNum.value > p) pageNum.value = p })

async function load() {
    loading.value = true
    error.value = ''
    try {
        stats.value = await getDeptStats(myDept())
        pageNum.value = 1
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

function goPage(p) {
    if (p < 1 || p > pages.value) return
    pageNum.value = p
}

onMounted(load)
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">预警人员清单</h2>
        <p class="text-gray-500 text-sm mt-1">{{ myDept() }} · 本部门预警教师（每页 10 人）</p>
    </div>

    <!-- 三级预警人数卡片：真实统计 -->
    <div class="grid grid-cols-3 gap-4 mb-5">
        <div class="card border-l-4 border-danger"><div class="text-danger text-sm font-medium">重度预警</div><div class="text-2xl font-bold mt-1">{{ stats?.heavy ?? 0 }} 人</div></div>
        <div class="card border-l-4 border-warning"><div class="text-warning text-sm font-medium">中度预警</div><div class="text-2xl font-bold mt-1">{{ stats?.medium ?? 0 }} 人</div></div>
        <div class="card border-l-4 border-accent"><div class="text-accent text-sm font-medium">轻度预警</div><div class="text-2xl font-bold mt-1">{{ stats?.light ?? 0 }} 人</div></div>
    </div>

    <div class="card">
        <div v-if="error" class="mb-3 px-3 py-2 bg-red-50 text-red-600 text-sm rounded">{{ error }}</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">序号</th>
                    <th class="table-th">姓名</th>
                    <th class="table-th">工号</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">综合得分</th>
                    <th class="table-th">等级</th>
                    <th class="table-th">预警原因</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading">
                    <td colspan="7" class="table-td text-center text-gray-400">加载中...</td>
                </tr>
                <tr v-else-if="pageRows.length === 0">
                    <td colspan="7" class="table-td text-center text-gray-400">本部门暂无预警教师</td>
                </tr>
                <tr v-for="(w, idx) in pageRows" :key="w.empNo" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td text-gray-400">{{ (pageNum - 1) * pageSize + idx + 1 }}</td>
                    <td class="table-td font-medium">{{ w.name }}</td>
                    <td class="table-td font-mono">{{ w.empNo }}</td>
                    <td class="table-td">{{ w.title || '-' }}</td>
                    <td class="table-td font-medium text-primary">{{ w.total ?? '-' }}</td>
                    <td class="table-td"><span class="tag" :class="levelMap[w.level]?.cls">{{ levelMap[w.level]?.text }}</span></td>
                    <td class="table-td text-gray-500 text-xs">{{ (w.reasons || []).join('、') }}</td>
                </tr>
            </tbody>
        </table>
        <PaginationBar :total="warnList.length" :page="pageNum" :pages="pages" :page-size="pageSize" @change="goPage" />
    </div>
</template>
