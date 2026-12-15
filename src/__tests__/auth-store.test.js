// auth store 单测
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'
import { TOKEN_KEY, USER_KEY } from '@/api/http'

// mock @/api/user 的 login / logout
const mockLogin = vi.fn()
const mockLogout = vi.fn()
vi.mock('@/api/user', () => ({
    login: (...args) => mockLogin(...args),
    logout: (...args) => mockLogout(...args),
    changePassword: vi.fn(),
    listUsers: vi.fn(),
    addUser: vi.fn(),
    updateUserRole: vi.fn(),
    updateUserStatus: vi.fn()
}))

// 还需要 mock @/api/dept，因为 auth.js 登录成功会调 loadDepts()
vi.mock('@/api/dept', () => ({
    listDeptNames: vi.fn().mockResolvedValue(['智能控制与应用', '先进装备制造'])
}))

const TOKEN = 'tk-xxx'
const USER_TEACHER = { userId: 'T001', name: '张老师', role: 'teacher', dept: '智能控制与应用', empNo: 'E001', status: 1 }
const USER_DEPT = { userId: 'D001', name: '李主任', role: 'dept', dept: '智能控制与应用', empNo: 'E002', status: 1 }
const USER_ADMIN = { userId: 'A001', name: '王老师', role: 'admin', dept: '', empNo: 'E003', status: 1 }

describe('auth store', () => {
    let store
    let pinia

    beforeEach(() => {
        localStorage.clear()
        mockLogin.mockReset()
        mockLogout.mockReset()

        pinia = createPinia()
        setActivePinia(pinia)
        store = useAuthStore()
    })

    afterEach(() => {
        setActivePinia(null)
    })

    describe('login()', () => {
        it('成功时 token / user 写入 state，isLoggedIn=true', async () => {
            mockLogin.mockResolvedValue({ token: TOKEN, user: USER_TEACHER })
            const user = await store.login('T001', 'pw')
            expect(mockLogin).toHaveBeenCalledWith({ userId: 'T001', password: 'pw' })
            expect(store.token).toBe(TOKEN)
            expect(store.user).toEqual(USER_TEACHER)
            expect(store.isLoggedIn).toBe(true)
            expect(user).toEqual(USER_TEACHER)
            expect(localStorage.getItem(TOKEN_KEY)).toBe(TOKEN)
            expect(localStorage.getItem(USER_KEY)).toBe(JSON.stringify(USER_TEACHER))
        })

        it('失败时 token 清空，isLoggedIn=false，error 透传', async () => {
            mockLogin.mockRejectedValue(new Error('账号或密码错误'))
            await expect(store.login('bad', 'bad')).rejects.toThrow('账号或密码错误')
            expect(store.token).toBe('')
            expect(store.user).toBe(null)
            expect(store.isLoggedIn).toBe(false)
        })
    })

    describe('logout()', () => {
        it('清空 token / user，并调两次 localStorage.removeItem', async () => {
            // 先登录进去
            mockLogin.mockResolvedValue({ token: TOKEN, user: USER_TEACHER })
            await store.login('T001', 'pw')

            const rm = vi.spyOn(Storage.prototype, 'removeItem')
            mockLogout.mockResolvedValue()
            await store.logout()

            expect(store.token).toBe('')
            expect(store.user).toBe(null)
            expect(store.isLoggedIn).toBe(false)
            expect(rm).toHaveBeenCalledWith(TOKEN_KEY)
            expect(rm).toHaveBeenCalledWith(USER_KEY)
            rm.mockRestore()
        })

        it('服务端 logout 失败时仍允许本地退出', async () => {
            mockLogin.mockResolvedValue({ token: TOKEN, user: USER_TEACHER })
            await store.login('T001', 'pw')

            mockLogout.mockRejectedValue(new Error('network'))
            await expect(store.logout()).resolves.not.toThrow()
            expect(store.isLoggedIn).toBe(false)
        })
    })

    describe('getters — deptList / homePath / isAdmin / roleLabel', () => {
        it('deptList 返回数组（默认兜底）', () => {
            expect(Array.isArray(store.deptList)).toBe(true)
            expect(store.deptList.length).toBeGreaterThan(0)
        })

        it('homePath — teacher → /teacher/dashboard', () => {
            store.user = USER_TEACHER
            expect(store.homePath).toBe('/teacher/dashboard')
        })
        it('homePath — dept → /dept/dashboard', () => {
            store.user = USER_DEPT
            expect(store.homePath).toBe('/dept/dashboard')
        })
        it('homePath — admin → /admin/dashboard', () => {
            store.user = USER_ADMIN
            expect(store.homePath).toBe('/admin/dashboard')
        })
        it('homePath — 未登录兜底 /login', () => {
            store.user = null
            expect(store.homePath).toBe('/login')
        })

        it('isAdmin 仅 admin 为 true', () => {
            store.user = USER_TEACHER
            expect(store.isAdmin).toBe(false)
            store.user = USER_ADMIN
            expect(store.isAdmin).toBe(true)
        })

        it('roleLabel 按 role 映射', () => {
            store.user = USER_TEACHER
            expect(store.roleLabel).toBe('青年教师')
            store.user = USER_DEPT
            expect(store.roleLabel).toBe('部门管理者')
            store.user = USER_ADMIN
            expect(store.roleLabel).toBe('校级管理者')
        })
    })
})
