// 路由守卫单测：用 createMemoryHistory + createRouter + createPinia
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

// mock api 层，避免 store init 期间网络请求
vi.mock('@/api/user', () => ({
    login: vi.fn().mockResolvedValue({ token: '', user: null }),
    logout: vi.fn(),
    changePassword: vi.fn(),
    listUsers: vi.fn(),
    addUser: vi.fn(),
    updateUserRole: vi.fn(),
    updateUserStatus: vi.fn()
}))
vi.mock('@/api/dept', () => ({
    listDeptNames: vi.fn().mockResolvedValue(['智能控制与应用'])
}))

// 真实路由表（懒加载组件这里只需要守卫能跑通，组件可以不解析）
const routes = [
    { path: '/login', name: 'login', component: {}, meta: { public: true, title: '登录' } },
    {
        path: '/',
        component: {},
        children: [
            { path: 'teacher/dashboard', name: 'teacher-dashboard', component: {}, meta: { roles: ['teacher'] } },
            { path: 'dept/dashboard', name: 'dept-dashboard', component: {}, meta: { roles: ['dept'] } },
            { path: 'admin/dashboard', name: 'admin-dashboard', component: {}, meta: { roles: ['admin'] } }
        ]
    }
]

function makeRouter(pinia) {
    setActivePinia(pinia)
    const auth = useAuthStore()

    const r = createRouter({ history: createMemoryHistory(), routes })
    r.beforeEach(to => {
        if (to.meta.public) return auth.isLoggedIn ? auth.homePath : true
        if (!auth.isLoggedIn) return { name: 'login', query: { redirect: to.fullPath } }
        if (to.path === '/') return auth.homePath
        const allowed = to.meta.roles
        if (allowed && !allowed.includes(auth.role)) return auth.homePath
        return true
    })
    return { r, auth }
}

async function afterTick() {
    // router.push 是异步的，要等导航完成
    await new Promise(r => setTimeout(r, 0))
}

describe('role guard', () => {
    let pinia
    let store

    beforeEach(() => {
        localStorage.clear()
        pinia = createPinia()
        setActivePinia(pinia)
        store = useAuthStore()
    })

    afterEach(() => {
        setActivePinia(null)
    })

    it('未登录访问 /teacher/dashboard → 重定向到 /login 且带 query.redirect', async () => {
        const { r } = makeRouter(pinia)
        await r.push('/teacher/dashboard')
        await afterTick()
        const current = r.currentRoute.value
        expect(current.path).toBe('/login')
        expect(current.query.redirect).toBe('/teacher/dashboard')
    })

    it('已登录 teacher 访问 /admin/dashboard → 重定向到 homePath(/teacher/dashboard)', async () => {
        store.token = 'tk'
        store.user = { userId: 'T001', role: 'teacher', name: '张' }
        const { r } = makeRouter(pinia)
        await r.push('/admin/dashboard')
        await afterTick()
        expect(r.currentRoute.value.path).toBe('/teacher/dashboard')
    })

    it('已登录 teacher 访问 / → 重定向到 /teacher/dashboard', async () => {
        store.token = 'tk'
        store.user = { userId: 'T001', role: 'teacher', name: '张' }
        const { r } = makeRouter(pinia)
        await r.push('/')
        await afterTick()
        expect(r.currentRoute.value.path).toBe('/teacher/dashboard')
    })

    it('已登录 admin 访问 /login → 重定向到 /admin/dashboard', async () => {
        store.token = 'tk'
        store.user = { userId: 'A001', role: 'admin', name: '王' }
        const { r } = makeRouter(pinia)
        await r.push('/login')
        await afterTick()
        expect(r.currentRoute.value.path).toBe('/admin/dashboard')
    })

    it('已登录 teacher 访问自己角色页面 → 允许通过', async () => {
        store.token = 'tk'
        store.user = { userId: 'T001', role: 'teacher', name: '张' }
        const { r } = makeRouter(pinia)
        await r.push('/teacher/dashboard')
        await afterTick()
        expect(r.currentRoute.value.path).toBe('/teacher/dashboard')
    })
})
