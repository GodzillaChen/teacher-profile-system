<script setup>
// @author skye17
// 审核中心（一级/二级权限共用）
// 把校级、部门管理者的各类审核集中到一个页面，内部用标签切换
// 后续新增审核类型：只需往 tabs 数组追加 { key, name, component } 一项，
// 菜单与页面结构都无需再改
import { computed, ref } from 'vue'
import AchievementAudit from './AchievementAudit.vue'
import EduRecordAudit from './EduRecordAudit.vue'

const props = defineProps({ role: { type: String, required: true } }) // 'admin' | 'dept'

const tabs = [
    { key: 'achievement', name: '教科研审核', component: AchievementAudit },
    { key: 'edu', name: '继续教育审核', component: EduRecordAudit }
]

const active = ref(tabs[0].key)
const current = computed(() => tabs.find(t => t.key === active.value) || tabs[0])
const isAdmin = computed(() => props.role === 'admin')
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">审核中心</h2>
        <p class="text-gray-500 text-sm mt-1">
            {{ isAdmin ? '集中处理全校教师提交的各类审核事项' : '集中处理本部门教师提交的各类审核事项' }}
        </p>
    </div>

    <!-- 审核类型标签：新增审核类型时只需在 tabs 中追加配置 -->
    <div class="flex gap-1 border-b border-border-light mb-5">
        <button v-for="t in tabs" :key="t.key" type="button"
            class="px-4 py-2 text-sm font-medium border-b-2 -mb-px transition-colors"
            :class="active === t.key
                ? 'border-primary text-primary'
                : 'border-transparent text-gray-500 hover:text-primary'"
            @click="active = t.key">
            {{ t.name }}
        </button>
    </div>

    <component :is="current.component" :role="role" embedded />
</template>
