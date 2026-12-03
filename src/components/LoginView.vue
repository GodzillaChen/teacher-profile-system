<script setup>
// @author skye17
// 登录页（对应原 HTML 的 #loginPage 区块和 handleLogin() 函数）
// 登录已接入后端 /api/auth/login：账号、密码、停用状态全部由服务端校验
import { ref } from 'vue'
import { store } from '../store.js'
import { login } from '../api/user.js'
import { menuConfig } from '../data/constants.js'

const loginId = ref('')   // 工号输入框内容（v-model 双向绑定）
const loginPwd = ref('')  // 密码输入框内容
const loading = ref(false) // 请求中标记：防止连点重复提交

// 登录流程：前端只做非空检查 → 调后端校验（账号不存在/密码错误/已停用都会返回友好提示）
async function handleLogin() {
    const id = loginId.value.trim()   // trim() 去除首尾空格
    const pwd = loginPwd.value.trim()
    if (!id || !pwd) { alert('请输入工号和密码'); return }

    loading.value = true
    try {
        // 校验通过：后端返回 { token, user }，user 含 role（决定加载哪套菜单）
        const res = await login({ userId: id, password: pwd })
        // 持久化登录态：刷新页面后由 store.js 从 localStorage 恢复，不用重新登录
        localStorage.setItem('tp_token', res.token)
        localStorage.setItem('tp_user', JSON.stringify(res.user))
        store.token = res.token
        // 写入全局状态 → App.vue 检测到 currentUser 变化，自动进入主系统
        store.currentUser = res.user
        store.currentMenu = menuConfig[res.user.role][0].key // 默认定位到该角色的第一个菜单页
    } catch (e) {
        alert(e.message) // 后端提示：账号不存在 / 密码错误 / 账号已停用 / 网络异常
    } finally {
        loading.value = false
    }
}
</script>

<template>
    <div class="fixed inset-0 flex">
        <!-- 左侧：系统品牌介绍区（深蓝底 + 装饰圆） -->
        <div class="w-1/2 bg-primary relative overflow-hidden">
            <div class="absolute inset-0 opacity-10">
                <!-- 装饰圆加漂浮动画：两圆速度/延迟不同，产生错落的呼吸感 -->
                <div class="absolute top-20 left-20 w-64 h-64 rounded-full bg-white animate-float"></div>
                <div class="absolute bottom-10 right-10 w-96 h-96 rounded-full bg-white animate-float-slow"></div>
            </div>
            <div class="relative z-10 h-full flex flex-col justify-center px-16">
                <div class="text-white">
                    <!-- 各行加 animate-fade-up，animationDelay 递增形成依次入场的级联动画 -->
                    <div class="text-4xl font-bold mb-4 animate-fade-up">青年教师数字画像评价系统</div>
                    <div class="text-xl text-white/80 mb-8 animate-fade-up" style="animation-delay:.12s">数字化评价 · 精准化诊断 · 专业化成长</div>
                    <div class="space-y-3 text-white/70 text-base">
                        <div class="flex items-center gap-3 animate-fade-up" style="animation-delay:.24s">
                            <div class="w-1.5 h-1.5 rounded-full bg-accent"></div>
                            五大维度综合能力画像
                        </div>
                        <div class="flex items-center gap-3 animate-fade-up" style="animation-delay:.36s">
                            <div class="w-1.5 h-1.5 rounded-full bg-accent"></div>
                            三级预警智能识别
                        </div>
                        <div class="flex items-center gap-3 animate-fade-up" style="animation-delay:.48s">
                            <div class="w-1.5 h-1.5 rounded-full bg-accent"></div>
                            三级权限分级管理
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- 右侧：登录表单区（工号 + 密码 + 演示账号提示） -->
        <div class="w-1/2 bg-white flex items-center justify-center">
            <!-- 表单整体淡入上浮入场 -->
            <div class="w-96 animate-fade-up">
                <div class="text-center mb-8">
                    <div class="text-2xl font-bold text-primary mb-2">账号登录</div>
                    <div class="text-gray-500 text-sm">请使用工号登录系统</div>
                </div>

                <div class="space-y-5">
                    <div>
                        <label class="block text-sm text-gray-600 mb-1.5">工号</label>
                        <input type="text" v-model="loginId" placeholder="请输入工号"
                            class="w-full px-4 py-2.5 border border-border-light rounded-md focus:outline-none focus:border-primary transition-colors">
                    </div>
                    <div>
                        <label class="block text-sm text-gray-600 mb-1.5">密码</label>
                        <input type="password" v-model="loginPwd" placeholder="请输入密码"
                            class="w-full px-4 py-2.5 border border-border-light rounded-md focus:outline-none focus:border-primary transition-colors">
                    </div>

                    <div class="text-xs text-gray-500 bg-bg-page p-3 rounded-md">
                        <div class="font-medium text-gray-600 mb-1">演示账号：</div>
                        <div>部门管理者：dept01 / 123456</div>
                        <div>青年教师：teacher01 / 123456</div>
                    </div>

                    <!-- 登录按钮：悬停时轻微上浮 + 阴影加深（btn-primary 自带 transition-all）；
                         请求期间 disabled 防止重复提交 -->
                    <button @click="handleLogin" :disabled="loading"
                        class="w-full btn-primary py-2.5 text-base font-medium hover:-translate-y-0.5 hover:shadow-lg disabled:opacity-60 disabled:cursor-not-allowed">
                        {{ loading ? '登录中...' : '登 录' }}
                    </button>
                </div>

                <div class="text-center text-xs text-gray-400 mt-10">
                    © 2026 青年教师数字画像评价系统
                </div>
            </div>
        </div>
    </div>
</template>
