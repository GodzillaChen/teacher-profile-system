<script setup>
// @author skye17
// 根组件：整个应用的骨架
// 职责：1) 根据登录状态切换「登录页 / 主系统」；2) 统一挂载 4 个全局弹窗
import { store } from './store.js'
import LoginView from './components/LoginView.vue'
import MainLayout from './components/MainLayout.vue'
import ChangePwdModal from './components/ChangePwdModal.vue'
import TeacherInfoModal from './components/TeacherInfoModal.vue'
import ImportModal from './components/ImportModal.vue'
import AddUserModal from './components/AddUserModal.vue'
</script>

<template>
    <!-- 未登录显示登录页；登录后 store.currentUser 有值，自动切换为主系统布局 -->
    <LoginView v-if="!store.currentUser" />
    <MainLayout v-else />

    <!-- 全局弹窗：组件内部用 v-if 读取 store 中的显隐状态，任何页面都能触发 -->
    <ChangePwdModal />
    <TeacherInfoModal />
    <ImportModal />
    <AddUserModal />
</template>
