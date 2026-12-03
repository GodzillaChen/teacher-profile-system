<script setup>
// @author skye17
// 校级管理端 - 全校预警总览
// 数据来源：GET /api/dept/stats（不传部门 = 全校）
//   warnTeachers：按等级（heavy/medium/light）与触发维度原因统计
//   teachers：用于把预警教师归属到部门
import { computed, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { getDimensions } from '../api/meta.js'
import { getDeptStats } from '../api/dept.js'

const dimensions = ref(['教学实绩', '科研产出', '教研发展', '专业成长', '师德师风'])
const stats = ref(null)
const loadError = ref('')

onMounted(async () => {
    try { dimensions.value = await getDimensions() } catch (e) { /* 保留默认维度 */ }
    try {
        stats.value = await getDeptStats() // 全校
    } catch (e) {
        loadError.value = e.message
    }
})

// 各维度预警人次：统计 warnTeachers 的原因里提到的维度
const warnCounts = computed(() => dimensions.value.map(d =>
    (stats.value?.warnTeachers || []).filter(w =>
        (w.reasons || []).some(r => String(r).startsWith(d))).length
))

// 各部门预警统计：按教师的部门归属聚合重度/中度/轻度
const rows = computed(() => {
    const s = stats.value
    if (!s) return []
    const deptOf = new Map((s.teachers || []).map(t => [t.empNo, t.dept]))
    const groups = {}
    store.deptList.forEach(d => { groups[d] = { d, h: 0, m: 0, l: 0, n: 0 } })
    ;(s.teachers || []).forEach(t => {
        if (groups[t.dept]) groups[t.dept].n++
    })
    ;(s.warnTeachers || []).forEach(w => {
        const g = groups[deptOf.get(w.empNo)]
        if (!g) return
        if (w.level === 'heavy') g.h++
        else if (w.level === 'medium') g.m++
        else if (w.level === 'light') g.l++
    })
    return store.deptList.map(d => {
        const g = groups[d]
        const t = g.h + g.m + g.l
        return {
            d,
            h: g.h,
            m: g.m,
            l: g.l,
            t,
            r: g.n ? ((t / g.n) * 100).toFixed(1) + '%' : '0.0%'
        }
    })
})
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">全校预警总览</h2>
        <p class="text-gray-500 text-sm mt-1">各维度、各部门预警分布（数据实时统计）</p>
        <p v-if="loadError" class="text-danger text-sm mt-1">{{ loadError }}</p>
    </div>
    <div class="grid grid-cols-5 gap-4 mb-5">
        <div v-for="(dim, idx) in dimensions" :key="dim" class="card">
            <div class="text-gray-500 text-sm mb-1">{{ dim }}</div>
            <div class="text-2xl font-bold text-danger">{{ warnCounts[idx] }}</div>
            <div class="text-xs text-gray-400 mt-1">预警人次</div>
        </div>
    </div>
    <div class="card">
        <div class="font-medium text-gray-800 mb-3">各部门预警人数统计</div>
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">部门</th>
                    <th class="table-th">重度</th>
                    <th class="table-th">中度</th>
                    <th class="table-th">轻度</th>
                    <th class="table-th">合计</th>
                    <th class="table-th">预警率</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="rows.length === 0">
                    <td colspan="6" class="table-td text-center text-gray-400 py-8">暂无数据</td>
                </tr>
                <tr v-for="(x, idx) in rows" :key="x.d" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td font-medium">{{ x.d }}</td>
                    <td class="table-td text-danger">{{ x.h }}</td>
                    <td class="table-td text-warning">{{ x.m }}</td>
                    <td class="table-td text-accent">{{ x.l }}</td>
                    <td class="table-td font-medium">{{ x.t }}</td>
                    <td class="table-td">{{ x.r }}</td>
                </tr>
            </tbody>
        </table>
    </div>
</template>
