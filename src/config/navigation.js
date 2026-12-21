// @author skye17
// 导航配置：按角色分组，组内顺序即侧栏顺序
// icon 为 AppIcon 的图标名（线性 SVG），在任意分辨率 / 缩放比例下都能保持清晰
// key 只用于渲染，权限由 route.meta.roles 与路由守卫控制
export const navigation = {
    teacher: [
        {
            label: '我的档案',
            items: [
                { key: 'dashboard', icon: 'dashboard', name: '个人画像总览', to: '/teacher/dashboard' },
                { key: 'profile', icon: 'profile', name: '基本信息', to: '/teacher/profile' },
                { key: 'portrait', icon: 'teacher', name: '教师画像', to: '/teacher/portrait' }
            ]
        },
        {
            label: '评价与成长',
            items: [
                { key: 'report', icon: 'report', name: '详细评价报告', to: '/teacher/report' },
                { key: 'growth', icon: 'growth', name: '成长趋势分析', to: '/teacher/growth' },
                { key: 'data', icon: 'trophy', name: '教科研', to: '/teacher/data' }
            ]
        }
    ],

    dept: [
        {
            label: '部门概览',
            items: [
                { key: 'dashboard', icon: 'dashboard', name: '部门师资大盘', to: '/dept/dashboard' },
                { key: 'teachers', icon: 'users', name: '教师画像查询', to: '/dept/teachers' },
                { key: 'warnings', icon: 'warning', name: '预警人员清单', to: '/dept/warnings' },
                { key: 'analysis', icon: 'analysis', name: '维度短板分析', to: '/dept/analysis' },
                { key: 'export', icon: 'export', name: '报表导出', to: '/dept/export' }
            ]
        },
        {
            label: '审核与维护',
            items: [
                { key: 'audit', icon: 'audit', name: '审核中心', to: '/dept/audit' },
                { key: 'maintain', icon: 'tool', name: '数据维护', to: '/dept/maintain' },
                { key: 'directory', icon: 'directory', name: '教师信息', to: '/dept/directory' }
            ]
        },
        {
            label: '归档',
            items: [{ key: 'archive', icon: 'archive', name: '历史档案', to: '/dept/archive' }]
        }
    ],

    admin: [
        {
            label: '全校概览',
            items: [
                { key: 'dashboard', icon: 'dashboard', name: '全校师资总看板', to: '/admin/dashboard' },
                { key: 'compare', icon: 'compare', name: '部门对比分析', to: '/admin/compare' },
                { key: 'growth', icon: 'growth', name: '成长分析', to: '/admin/growth' },
                { key: 'teachers', icon: 'search', name: '个体画像抽查', to: '/admin/teachers' },
                { key: 'warnings', icon: 'warning', name: '全校预警总览', to: '/admin/warnings' }
            ]
        },
        {
            label: '审核与维护',
            items: [
                { key: 'audit', icon: 'audit', name: '审核中心', to: '/admin/audit' },
                { key: 'maintain', icon: 'tool', name: '数据维护', to: '/admin/maintain' },
                { key: 'system', icon: 'settings', name: '系统管理', to: '/admin/system' }
            ]
        }
    ]
}

/** 校级管理员的「设置」面板：全局低频页面收纳在此 */
export const adminSettings = [
    { key: 'logs', icon: 'logs', name: '操作日志', desc: '接口操作留痕与审计追溯', to: '/admin/logs' },
    { key: 'archive', icon: 'archive', name: '历史档案', desc: '全校教师画像汇总归档', to: '/admin/archive' }
]
