// @author skye17
// 路由表：所有页面按角色分区、懒加载
// 权限：meta.perm（权限点，优先）与 meta.roles（兼容期角色白名单）双读，守卫统一拦截
//      未登录跳登录页并记录来源；审核中心只保留校级（兜底）与人事（唯一常规审核人）
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const AppShell = () => import('@/layouts/AppShell.vue')

const routes = [
    {
        path: '/error',
        name: 'error',
        component: () => import('@/views/errors/ErrorPage.vue'),
        meta: { public: true, title: '出错了' }
    },
    {
        path: '/login',
        name: 'login',
        component: () => import('@/views/auth/LoginView.vue'),
        meta: { public: true, title: '登录' }
    },
    {
        path: '/',
        component: AppShell,
        children: [
            // ---------- 教师端 ----------
            {
                path: 'teacher/dashboard',
                name: 'teacher-dashboard',
                component: () => import('@/views/teacher/TDashboard.vue'),
                meta: { roles: ['teacher'], title: '个人画像总览', group: '我的档案' }
            },
            {
                path: 'teacher/profile',
                name: 'teacher-profile',
                component: () => import('@/views/teacher/TProfile.vue'),
                meta: { roles: ['teacher'], title: '基本信息', group: '我的档案' }
            },
            {
                path: 'teacher/portrait',
                name: 'teacher-portrait',
                component: () => import('@/views/teacher/TPortrait.vue'),
                meta: { roles: ['teacher'], title: '教师画像', group: '我的档案' }
            },
            {
                path: 'teacher/report',
                name: 'teacher-report',
                component: () => import('@/views/teacher/TReport.vue'),
                meta: { roles: ['teacher'], title: '详细评价报告', group: '评价与成长' }
            },
            {
                path: 'teacher/growth',
                name: 'teacher-growth',
                component: () => import('@/views/teacher/TGrowth.vue'),
                meta: { roles: ['teacher'], title: '成长趋势分析', group: '评价与成长' }
            },
            {
                path: 'teacher/data',
                name: 'teacher-research',
                component: () => import('@/views/teacher/TResearch.vue'),
                meta: { roles: ['teacher'], title: '教科研', group: '评价与成长' }
            },

            // ---------- 部门端 ----------
            {
                path: 'dept/dashboard',
                name: 'dept-dashboard',
                component: () => import('@/views/dept/DDashboard.vue'),
                meta: { roles: ['dept'], title: '部门师资大盘', group: '部门概览' }
            },
            {
                path: 'dept/teachers',
                name: 'dept-teachers',
                component: () => import('@/views/dept/DTeachers.vue'),
                meta: { roles: ['dept'], title: '教师画像查询', group: '部门概览' }
            },
            {
                path: 'dept/warnings',
                name: 'dept-warnings',
                component: () => import('@/views/dept/DWarnings.vue'),
                meta: { roles: ['dept'], title: '预警人员清单', group: '部门概览' }
            },
            {
                path: 'dept/analysis',
                name: 'dept-analysis',
                component: () => import('@/views/dept/DAnalysis.vue'),
                meta: { roles: ['dept'], title: '维度短板分析', group: '部门概览' }
            },
            {
                path: 'dept/export',
                name: 'dept-export',
                component: () => import('@/views/dept/DExport.vue'),
                meta: { roles: ['dept'], title: '报表导出', group: '部门概览' }
            },
            {
                path: 'dept/maintain',
                name: 'dept-maintain',
                component: () => import('@/views/shared/Maintenance.vue'),
                meta: { roles: ['dept'], title: '数据维护', group: '审核与维护' }
            },
            {
                path: 'dept/directory',
                name: 'dept-directory',
                component: () => import('@/views/shared/Directory.vue'),
                meta: { roles: ['dept'], title: '教师信息', group: '审核与维护' }
            },
            {
                path: 'dept/archive',
                name: 'dept-archive',
                component: () => import('@/views/shared/Archive.vue'),
                meta: { roles: ['dept'], title: '历史档案', group: '归档' }
            },

            // ---------- 人事端（单级审核唯一常规审核人） ----------
            {
                path: 'hr/dashboard',
                name: 'hr-dashboard',
                component: () => import('@/views/hr/HRDashboard.vue'),
                meta: { roles: ['hr'], perm: 'dashboard:read', title: '师资总览', group: '看板' }
            },
            {
                path: 'hr/audit',
                name: 'hr-audit',
                component: () => import('@/views/hr/HRAudit.vue'),
                meta: { roles: ['hr'], perm: 'achievement:audit', title: '审核中心', group: '审核' }
            },
            {
                path: 'hr/teachers',
                name: 'hr-teachers',
                component: () => import('@/views/hr/HRTeachers.vue'),
                meta: { roles: ['hr'], perm: 'profile:read', title: '教师档案查询', group: '查询' }
            },

            // ---------- 校级端 ----------
            {
                path: 'admin/dashboard',
                name: 'admin-dashboard',
                component: () => import('@/views/admin/ADashboard.vue'),
                meta: { roles: ['admin'], title: '全校师资总看板', group: '全校概览' }
            },
            {
                path: 'admin/compare',
                name: 'admin-compare',
                component: () => import('@/views/admin/ACompare.vue'),
                meta: { roles: ['admin'], title: '部门对比分析', group: '全校概览' }
            },
            {
                path: 'admin/growth',
                name: 'admin-growth',
                component: () => import('@/views/admin/AGrowth.vue'),
                meta: { roles: ['admin'], title: '成长分析', group: '全校概览' }
            },
            {
                path: 'admin/teachers',
                name: 'admin-teachers',
                component: () => import('@/views/admin/ATeachers.vue'),
                meta: { roles: ['admin'], title: '个体画像抽查', group: '全校概览' }
            },
            {
                path: 'admin/warnings',
                name: 'admin-warnings',
                component: () => import('@/views/admin/AWarnings.vue'),
                meta: { roles: ['admin'], title: '全校预警总览', group: '全校概览' }
            },
            {
                path: 'admin/audit',
                name: 'admin-audit',
                component: () => import('@/views/admin/AAudit.vue'),
                meta: { roles: ['admin'], title: '审核中心', group: '审核与维护' }
            },
            {
                path: 'admin/maintain',
                name: 'admin-maintain',
                component: () => import('@/views/shared/Maintenance.vue'),
                meta: { roles: ['admin'], title: '数据维护', group: '审核与维护' }
            },
            {
                path: 'admin/system',
                name: 'admin-system',
                component: () => import('@/views/admin/ASystem.vue'),
                meta: { roles: ['admin'], title: '系统管理', group: '审核与维护' }
            },
            {
                path: 'admin/logs',
                name: 'admin-logs',
                component: () => import('@/views/admin/ALogs.vue'),
                meta: { roles: ['admin'], title: '操作日志', group: '系统设置' }
            },
            {
                path: 'admin/archive',
                name: 'admin-archive',
                component: () => import('@/views/shared/Archive.vue'),
                meta: { roles: ['admin'], title: '历史档案', group: '系统设置' }
            }
        ]
    },
    {
        path: '/error',
        name: 'error',
        component: () => import('@/views/errors/ErrorPage.vue'),
        meta: { public: true, title: '出错了' }
    },
    // 未知路径统一回到入口，由守卫按角色重新定位
    { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
    history: createWebHistory(),
    routes,
    scrollBehavior: () => ({ top: 0 })
})

// 懒加载 chunk 失败等路由级异常统一打到控制台
router.onError((err) => {
    console.error('[Router onError]', err)
})

router.beforeEach(to => {
    const auth = useAuthStore()

    // 已登录访问登录页：直接回角色首页
    if (to.meta.public) return auth.isLoggedIn ? auth.homePath : true

    if (!auth.isLoggedIn) {
        return { name: 'login', query: { redirect: to.fullPath } }
    }

    // 根路径按角色落到各自首页
    if (to.path === '/') return auth.homePath

    // 越权访问：静默回到自己角色的首页
    // 先按权限点（meta.perm）判定，兼容期再叠加角色白名单（meta.roles）
    const need = to.meta.perm
    if (need && !auth.can(need)) return auth.homePath

    const allowed = to.meta.roles
    if (allowed && !allowed.includes(auth.role)) return auth.homePath

    return true
})

router.afterEach(to => {
    document.title = to.meta.title ? `${to.meta.title} · 青年教师数字画像评价系统` : '青年教师数字画像评价系统'
})

export default router
