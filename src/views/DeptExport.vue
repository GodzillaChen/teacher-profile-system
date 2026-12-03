<script setup>
// @author skye17
// 部门管理端 - 报表导出（真实数据版）
// 数据源：GET /api/dept/stats?dept=本部门 的 teachers（教师明细）与 warnTeachers（预警清单）
// "生成报表"= 浏览器打印当前报表（window.print），可在打印对话框里另存为 PDF
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { getDeptStats } from '../api/dept.js'

const stats = ref(null)
const loading = ref(false)
const error = ref('')
const reportType = ref('summary') // summary 汇总表 / warn 预警清单

const myDept = () => store.currentUser?.dept || ''

onMounted(load)

async function load() {
    loading.value = true
    error.value = ''
    try {
        stats.value = await getDeptStats(myDept())
    } catch (e) {
        error.value = e.message
    } finally {
        loading.value = false
    }
}

// 报表标题（打印时显示）
const reportTitle = computed(() =>
    reportType.value === 'summary' ? '部门师资评价汇总表' : '预警人员清单')

const levelMap = {
    heavy: { text: '重度预警', cls: 'bg-danger/10 text-danger' },
    medium: { text: '中度预警', cls: 'bg-warning/10 text-warning' },
    light: { text: '轻度预警', cls: 'bg-accent/10 text-accent' }
}

// 生成报表：调用浏览器打印（可另存为 PDF）
function printReport() {
    window.print()
}
</script>

<template>
    <div class="mb-5 flex justify-between items-center">
        <div>
            <h2 class="text-xl font-bold text-primary">报表导出</h2>
            <p class="text-gray-500 text-sm mt-1">{{ myDept() }} · 生成并打印本部门师资报表（可另存为 PDF）</p>
        </div>
        <button class="btn-primary" :disabled="loading" @click="printReport">🖨 生成报表</button>
    </div>

    <div class="card mb-4">
        <div class="flex gap-4 text-sm items-center">
            <label class="flex items-center gap-2 cursor-pointer"><input type="radio" value="summary" v-model="reportType">部门师资评价汇总表</label>
            <label class="flex items-center gap-2 cursor-pointer"><input type="radio" value="warn" v-model="reportType">预警人员清单</label>
        </div>
    </div>

    <div v-if="error" class="card text-sm text-red-600 mb-4">{{ error }}</div>

    <!-- 打印区：浏览器打印只输出这块内容 -->
    <div id="print-area" class="card">
        <div class="text-center mb-4">
            <div class="font-bold text-primary">{{ reportTitle }}</div>
            <div class="text-xs text-gray-400 mt-1">{{ myDept() }} · 2025-2026学年 第二学期 · 生成日期 {{ new Date().toLocaleDateString() }}</div>
        </div>

        <!-- 汇总表：本部门教师明细（真实数据） -->
        <table v-if="reportType === 'summary'" class="w-full">
            <thead>
                <tr>
                    <th class="table-th">工号</th>
                    <th class="table-th">姓名</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">教龄</th>
                    <th class="table-th">学历</th>
                    <th class="table-th">综合得分</th>
                    <th class="table-th">等级</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading"><td colspan="7" class="table-td text-center text-gray-400">加载中...</td></tr>
                <tr v-else-if="!stats?.teachers?.length"><td colspan="7" class="table-td text-center text-gray-400">暂无数据</td></tr>
                <tr v-for="t in stats?.teachers || []" :key="t.empNo" class="table-row">
                    <td class="table-td font-mono">{{ t.empNo }}</td>
                    <td class="table-td font-medium">{{ t.name }}</td>
                    <td class="table-td">{{ t.title || '-' }}</td>
                    <td class="table-td">{{ t.teachYears != null ? t.teachYears + ' 年' : '-' }}</td>
                    <td class="table-td">{{ t.education || '-' }}</td>
                    <td class="table-td font-medium text-primary">{{ t.total ?? '-' }}</td>
                    <td class="table-td">{{ t.level || '-' }}</td>
                </tr>
            </tbody>
        </table>

        <!-- 预警清单：本部门预警教师（真实数据） -->
        <table v-else class="w-full">
            <thead>
                <tr>
                    <th class="table-th">工号</th>
                    <th class="table-th">姓名</th>
                    <th class="table-th">职称</th>
                    <th class="table-th">综合得分</th>
                    <th class="table-th">等级</th>
                    <th class="table-th">预警原因</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="loading"><td colspan="6" class="table-td text-center text-gray-400">加载中...</td></tr>
                <tr v-else-if="!stats?.warnTeachers?.length"><td colspan="6" class="table-td text-center text-gray-400">本部门暂无预警教师</td></tr>
                <tr v-for="w in stats?.warnTeachers || []" :key="w.empNo" class="table-row">
                    <td class="table-td font-mono">{{ w.empNo }}</td>
                    <td class="table-td font-medium">{{ w.name }}</td>
                    <td class="table-td">{{ w.title || '-' }}</td>
                    <td class="table-td font-medium text-primary">{{ w.total ?? '-' }}</td>
                    <td class="table-td"><span class="tag" :class="levelMap[w.level]?.cls">{{ levelMap[w.level]?.text }}</span></td>
                    <td class="table-td text-gray-500 text-xs">{{ (w.reasons || []).join('、') }}</td>
                </tr>
            </tbody>
        </table>
    </div>
</template>

<style scoped>
/* 打印样式：只打印报表区，隐藏侧边栏等页面元素由浏览器默认处理；
   这里保证报表区在打印时占满宽度、无背景干扰 */
@media print {
    #print-area {
        box-shadow: none;
        border: none;
    }
}
</style>
