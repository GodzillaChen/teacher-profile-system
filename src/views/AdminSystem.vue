<script setup>
// @author skye17
// 校级管理端 - 系统管理（合并页：教师信息管理 + 账号与权限 + 部门管理）
// 三个模块原来各占一个菜单，日常维护时来回切换不便，合并后用页签在同一页切换
// 子模块组件保留各自的数据加载逻辑，切走即卸载、切回重新拉取，保证看到的是最新数据
import { ref } from 'vue'
import { store } from '../store.js'
import TeacherInfoManage from './TeacherInfoManage.vue'
import AdminAccount from './AdminAccount.vue'
import AdminDept from './AdminDept.vue'

// 页签配置：key 决定渲染哪个子模块，name 显示在页签栏
const tabs = [
    { key: 'teacher', name: '教师信息管理' },
    { key: 'account', name: '账号与权限' },
    { key: 'dept', name: '部门管理' }
]
const activeTab = ref('teacher') // 默认落在「教师信息管理」

// 「+ 新增账号」按钮只在账号页签下出现（打开弹窗的逻辑与原来一致）
function openAddUser() {
    store.showAddUserModal = true
}
</script>

<template>
    <div class="mb-5 flex justify-between items-center">
        <div>
            <h2 class="text-xl font-bold text-primary">系统管理</h2>
            <p class="text-gray-500 text-sm mt-1">教师档案、账号权限、部门字典统一维护（仅校级管理员可操作；部门改名自动同步教师与账号）</p>
        </div>
        <button v-if="activeTab === 'account'" class="btn-primary" @click="openAddUser">+ 新增账号</button>
    </div>

    <!-- 页签栏：复用教师画像页的页签样式（选中项主色 + 底部短横线展开动画） -->
    <div class="bg-white rounded-lg border border-border-light mb-5 px-3 flex items-center gap-1 overflow-x-auto">
        <button v-for="tab in tabs" :key="tab.key"
            class="relative px-4 py-3 text-sm whitespace-nowrap transition-colors"
            :class="activeTab === tab.key ? 'text-primary font-medium' : 'text-gray-600 hover:text-accent'"
            @click="activeTab = tab.key">
            {{ tab.name }}
            <span v-if="activeTab === tab.key"
                class="absolute left-4 right-4 bottom-0 h-0.5 rounded-full bg-primary animate-tab-line"></span>
        </button>
    </div>

    <!-- 内容区：按页签切换子模块，带页面切换过渡动画 -->
    <Transition name="page" mode="out-in">
        <div :key="activeTab">
            <TeacherInfoManage v-if="activeTab === 'teacher'" />
            <AdminAccount v-else-if="activeTab === 'account'" />
            <AdminDept v-else />
        </div>
    </Transition>
</template>
