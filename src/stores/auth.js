// @author skye17
// 登录态与全局字典：token、当前用户、部门列表
import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi } from '@/api/user'
import { listDeptNames } from '@/api/dept'
import { TOKEN_KEY, USER_KEY } from '@/api/http'

// 默认部门兜底：后端不可用时页面下拉框仍可用（登录后会以接口结果覆盖）
const DEFAULT_DEPTS = ['智能控制与应用', '先进装备制造', '数字信息与服务', '公共基础']

function readUser() {
    try {
        const raw = localStorage.getItem(USER_KEY)
        return raw ? JSON.parse(raw) : null
    } catch (e) {
        return null
    }
}

export const useAuthStore = defineStore('auth', {
    state: () => ({
        token: localStorage.getItem(TOKEN_KEY) || '',
        user: readUser(),
        deptList: [...DEFAULT_DEPTS]
    }),

    getters: {
        isLoggedIn: state => Boolean(state.token && state.user),
        role: state => state.user?.role || '',
        isAdmin: state => state.user?.role === 'admin',
        isDept: state => state.user?.role === 'dept',
        isHr: state => state.user?.role === 'hr',
        isTeacher: state => state.user?.role === 'teacher',
        displayName: state => state.user?.name || state.user?.userId || '',
        empNo: state => state.user?.empNo || '',
        // 权限清单由后端登录接口下发（[{code, scope}]），前端只消费、不复制矩阵
        permissions: state => state.user?.permissions || [],
        scopeOf: state => code =>
            (state.user?.permissions || []).find(p => p.code === code)?.scope || 'NONE',
        can: state => code =>
            Boolean((state.user?.permissions || []).some(p => p.code === code && p.scope && p.scope !== 'NONE')),
        roleLabel: state =>
            ({ teacher: '青年教师', dept: '部门管理者', hr: '人事管理员', admin: '校级管理者' }[state.user?.role] || ''),
        // 每个角色的首页：登录后与越权访问时都回到这里
        homePath: state => {
            const map = {
                teacher: '/teacher/dashboard',
                dept: '/dept/dashboard',
                hr: '/hr/dashboard',
                admin: '/admin/dashboard'
            }
            return map[state.user?.role] || '/login'
        }
    },

    actions: {
        async login(userId, password) {
            const data = await loginApi({ userId, password })
            this.token = data.token
            this.user = data.user
            localStorage.setItem(TOKEN_KEY, data.token)
            localStorage.setItem(USER_KEY, JSON.stringify(data.user))
            this.loadDepts()
            return data.user
        },

        async logout() {
            try {
                await logoutApi()
            } catch (e) {
                // 服务端注销失败也允许本地退出，避免卡在已登录状态
            } finally {
                this.clear()
            }
        },

        clear() {
            this.token = ''
            this.user = null
            localStorage.removeItem(TOKEN_KEY)
            localStorage.removeItem(USER_KEY)
        },

        async loadDepts() {
            try {
                const names = await listDeptNames()
                if (Array.isArray(names) && names.length) this.deptList = names
            } catch (e) {
                // 静默降级到默认部门
            }
        }
    }
})
