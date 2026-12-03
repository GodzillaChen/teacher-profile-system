<script setup>
// @author skye17
// 主系统布局（对应原 HTML 的 #mainApp 区块）
// 结构：顶部栏（标题 + 右上角用户菜单） / 左侧菜单（按角色渲染） / 右侧内容区（动态组件）
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { store } from '../store.js'
import { menuConfig, roleNameMap } from '../data/constants.js'
import { listDeptNames } from '../api/dept.js'
import { logout } from '../api/user.js'

// 右上角用户下拉菜单的显隐状态（由鼠标移入/移出事件驱动，见模板中的说明）
const userMenuOpen = ref(false)

// 右上角「设置」入口：仅校级管理者可见，收纳操作日志与历史档案这类全局低频页面
const settingsOpen = ref(false)
const settingsRef = ref(null)
const isAdmin = computed(() => store.currentUser?.role === 'admin')
const settingsItems = [
    { key: 'adminLog', name: '操作日志', icon: '📝', desc: '接口操作留痕与审计追溯' },
    { key: 'history', name: '历史档案', icon: '📁', desc: '全校教师画像汇总归档' }
]
// 当前所在页面来自设置面板时，顶部按钮保持高亮，避免用户失去方位感
const settingsActive = computed(() => settingsItems.some(item => item.key === store.currentMenu))

function goSettings(key) {
    store.currentMenu = key
    settingsOpen.value = false
}

// 点击面板外部关闭：设置面板与用户菜单不同，用点击驱动，需要主动收起
function handleDocClick(e) {
    if (settingsOpen.value && settingsRef.value && !settingsRef.value.contains(e.target)) {
        settingsOpen.value = false
    }
}

// Esc 关闭设置面板，键盘操作也能退出
function handleEsc(e) {
    if (e.key === 'Escape') settingsOpen.value = false
}

import TeacherDashboard from '../views/TeacherDashboard.vue'
import TeacherProfile from '../views/TeacherProfile.vue'
import TeacherPortrait from '../views/TeacherPortrait.vue'
import TeacherReport from '../views/TeacherReport.vue'
import TeacherGrowth from '../views/TeacherGrowth.vue'
import DataCenter from '../views/DataCenter.vue'
import HistoryArchive from '../views/HistoryArchive.vue'
import DeptDashboard from '../views/DeptDashboard.vue'
import DeptTeacher from '../views/DeptTeacher.vue'
import DeptWarning from '../views/DeptWarning.vue'
import DeptAnalyze from '../views/DeptAnalyze.vue'
import DeptExport from '../views/DeptExport.vue'
import DeptAudit from '../views/DeptAudit.vue'
import TeacherInfoManage from '../views/TeacherInfoManage.vue'
import AdminAudit from '../views/AdminAudit.vue'
import AdminDashboard from '../views/AdminDashboard.vue'
import AdminCompare from '../views/AdminCompare.vue'
import AdminGrowth from '../views/AdminGrowth.vue'
import AdminTeacher from '../views/AdminTeacher.vue'
import AdminWarning from '../views/AdminWarning.vue'
import AdminSystem from '../views/AdminSystem.vue'
import AdminOperationLog from '../views/AdminOperationLog.vue'
import DataMaintenance from '../views/DataMaintenance.vue'

// 进入主系统后拉取部门字典，写入 store.deptList：
// 全站部门下拉框/图表共用这一份，部门管理页改名后同样会刷新这里，实现动态生效
// 拉取失败保留 store 里的默认值（页面仍可用，只是看不到新部门）
onMounted(async () => {
    document.addEventListener('click', handleDocClick)
    document.addEventListener('keydown', handleEsc)
    // 刷新页面后 store.currentMenu 是空的（它不持久化），默认定位到当前角色第一个菜单，
    // 否则 <component :is="pageMap['']"> 会渲染空白
    if (!store.currentMenu && menus.value.length) {
        store.currentMenu = menus.value[0].key
    }
    try {
        store.deptList = await listDeptNames()
    } catch (e) {
        // 后端不可用时用默认部门兜底，不阻塞页面
    }
})

onBeforeUnmount(() => {
    document.removeEventListener('click', handleDocClick)
    document.removeEventListener('keydown', handleEsc)
})

// 根据当前登录角色取出对应的菜单配置（teacher / dept / admin 三套）
const menus = computed(() => menuConfig[store.currentUser.role])

// 菜单 key 与页面组件的映射表：配合 <component :is> 实现"点击菜单切换页面"
// 相当于一个轻量路由（真实项目可替换为 vue-router）
const pageMap = {
    dashboard: TeacherDashboard,
    profile: TeacherProfile,
    portrait: TeacherPortrait,
    report: TeacherReport,
    growth: TeacherGrowth,
    data: DataCenter,
    history: HistoryArchive,
    deptDashboard: DeptDashboard,
    deptTeacher: DeptTeacher,
    deptWarning: DeptWarning,
    deptAnalyze: DeptAnalyze,
    deptExport: DeptExport,
    deptTeacherInfo: TeacherInfoManage,
    deptAudit: DeptAudit,
    adminAudit: AdminAudit,
    adminDashboard: AdminDashboard,
    adminCompare: AdminCompare,
    adminGrowth: AdminGrowth,
    adminTeacher: AdminTeacher,
    adminWarning: AdminWarning,
    adminSystem: AdminSystem,
    adminLog: AdminOperationLog,
    dataMaintain: DataMaintenance
}

// 退出登录：先通知后端注销 token，再清空本地登录态；
// 无论接口成败都必须清理本地状态（finally），否则用户会卡在"退不出去"的状态
async function handleLogout() {
    userMenuOpen.value = false
    try {
        await logout()
    } catch (e) {
        // token 已过期/网络异常时后端注销失败，不影响本地退出
    } finally {
        localStorage.removeItem('tp_token')
        localStorage.removeItem('tp_user')
        store.token = ''
        store.currentUser = null
        store.currentMenu = ''
    }
}

// 打开修改密码弹窗（先收起下拉菜单，再弹窗）
function openPwdModal() {
    userMenuOpen.value = false
    store.showPwdModal = true
}
</script>

<template>
    <!-- 主系统整体布局：纵向分为顶栏 + 下部（侧边栏 + 内容区） -->
    <div class="h-screen flex flex-col">
        <!-- 顶部栏：系统标题 + 右上角用户菜单 -->
        <header class="h-14 bg-white border-b border-border-light flex items-center justify-between px-6 flex-shrink-0">
            <div class="flex items-center gap-3">
                <div class="text-primary font-bold text-lg">青年教师数字画像评价系统</div>
            </div>

            <div class="flex items-center gap-4">
                <!-- 设置入口（仅校级管理者）：把操作日志、历史档案这类全局低频页面收进右上角，
                     让左侧菜单专注日常业务；点击展开，点击外部或按 Esc 收起 -->
                <div v-if="isAdmin" ref="settingsRef" class="relative">
                    <button
                        class="flex items-center gap-2 h-9 pl-3 pr-3.5 rounded-md border transition-all duration-200"
                        :class="settingsActive
                            ? 'border-primary/40 bg-primary/5 text-primary'
                            : 'border-border-light text-gray-600 hover:border-primary/30 hover:bg-primary/5 hover:text-primary'"
                        @click="settingsOpen = !settingsOpen">
                        <!-- 齿轮图标：展开时顺时针转 90°，给点击一个明确的手感 -->
                        <svg class="w-4 h-4 transition-transform duration-300" :class="{ 'rotate-90': settingsOpen }"
                            viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7"
                            stroke-linecap="round" stroke-linejoin="round">
                            <circle cx="12" cy="12" r="3.2" />
                            <path d="M19.4 15a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.7 1.7 0 0 0-1.87-.34 1.7 1.7 0 0 0-1.03 1.56V21a2 2 0 1 1-4 0v-.11a1.7 1.7 0 0 0-1.11-1.56 1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.6 15a1.7 1.7 0 0 0-1.56-1.03H3a2 2 0 1 1 0-4h.11A1.7 1.7 0 0 0 4.67 8.9a1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.7 1.7 0 0 0 1.87.34H9a1.7 1.7 0 0 0 1-1.56V3a2 2 0 1 1 4 0v.11a1.7 1.7 0 0 0 1.03 1.56 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.7 1.7 0 0 0-.34 1.87V9a1.7 1.7 0 0 0 1.56 1H21a2 2 0 1 1 0 4h-.11a1.7 1.7 0 0 0-1.49 1z" />
                        </svg>
                        <span class="text-sm">设置</span>
                        <!-- 展开指示箭头：面板打开时翻转，和齿轮旋转一起构成开合反馈 -->
                        <svg class="w-3 h-3 text-gray-400 transition-transform duration-200"
                            :class="{ 'rotate-180': settingsOpen }"
                            viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"
                            stroke-linecap="round" stroke-linejoin="round">
                            <path d="M6 9l6 6 6-6" />
                        </svg>
                    </button>

                    <Transition name="drop">
                        <div v-show="settingsOpen"
                            class="absolute right-0 top-full mt-2 w-72 bg-white border border-border-light rounded-lg shadow-xl overflow-hidden z-50">
                            <div class="px-4 pt-3 pb-1.5 text-[11px] tracking-[.18em] text-gray-400">系统设置</div>
                            <div class="px-2 pb-2">
                                <div v-for="item in settingsItems" :key="item.key"
                                    class="settings-item" :class="{ active: store.currentMenu === item.key }"
                                    @click="goSettings(item.key)">
                                    <span class="settings-icon">{{ item.icon }}</span>
                                    <span class="flex-1 min-w-0">
                                        <span class="block text-sm leading-5">{{ item.name }}</span>
                                        <span class="block text-xs text-gray-400 truncate">{{ item.desc }}</span>
                                    </span>
                                    <span v-if="store.currentMenu === item.key"
                                        class="text-[11px] text-primary/70 flex-shrink-0">当前</span>
                                </div>
                            </div>
                            <div class="px-4 py-2 border-t border-border-light text-[11px] text-gray-400">
                                仅校级管理者可见
                            </div>
                        </div>
                    </Transition>
                </div>

                <!-- 用户下拉菜单：鼠标移入容器展开、移出收起（v-show 受 userMenuOpen 控制，
                     相比 CSS group-hover 更可靠，且从头像移向菜单时不会中途消失） -->
                <div class="relative" @mouseenter="userMenuOpen = true" @mouseleave="userMenuOpen = false">
                    <div class="flex items-center gap-2 cursor-pointer hover:text-accent transition-colors">
                        <div class="w-7 h-7 rounded-full bg-primary/10 flex items-center justify-center text-primary text-sm font-medium">
                            {{ store.currentUser.name.charAt(0) }}
                        </div>
                        <span class="text-sm">{{ store.currentUser.name }}</span>
                        <span class="text-xs text-gray-400">{{ roleNameMap[store.currentUser.role] }}</span>
                    </div>
                    <!-- 下拉菜单包一层 Transition：展开/收起时播放缩放淡入动画 -->
                    <Transition name="drop">
                        <div v-show="userMenuOpen" class="absolute right-0 top-full mt-1 w-36 bg-white border border-border-light rounded-md shadow-lg py-1 z-50">
                            <div class="px-4 py-2 text-sm hover:text-accent cursor-pointer transition-colors" @click="openPwdModal">修改密码</div>
                            <div class="px-4 py-2 text-sm hover:text-accent cursor-pointer transition-colors" @click="handleLogout">退出登录</div>
                        </div>
                    </Transition>
                </div>
            </div>
        </header>

        <div class="flex flex-1 overflow-hidden">
            <!-- 左侧菜单：按当前角色渲染菜单项，点击更新 store.currentMenu，active 类标出选中项 -->
            <aside class="w-56 bg-white border-r border-border-light flex-shrink-0 py-4 overflow-y-auto">
                <!-- 菜单项加 animate-slide-right 依次滑入，animationDelay 按 index 递增形成级联效果 -->
                <div v-for="(menu, i) in menus" :key="menu.key"
                    class="nav-item mx-2 mb-1 animate-slide-right"
                    :class="{ active: store.currentMenu === menu.key }"
                    :style="{ animationDelay: (i * 60) + 'ms' }"
                    @click="store.currentMenu = menu.key">
                    <span>{{ menu.icon }}</span>
                    <span>{{ menu.name }}</span>
                </div>
            </aside>
            <!-- 右侧内容区：根据 currentMenu 从 pageMap 取出对应页面组件动态渲染 -->
            <main class="flex-1 overflow-y-auto p-6">
                <!-- 页面切换过渡：mode="out-in" 让旧页先退出、新页再进入
                     注意：Transition 要求单根子元素，而各页面组件模板可能有多个根节点，
                     所以这里用一层带 :key 的 div 包裹（动画作用在这层 div 上） -->
                <Transition name="page" mode="out-in">
                    <div :key="store.currentMenu">
                        <component :is="pageMap[store.currentMenu]" />
                    </div>
                </Transition>
            </main>
        </div>
    </div>
</template>
