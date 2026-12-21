// @author skye17
// 导航配置：按角色分组，组内顺序即侧栏顺序；icon 沿用旧版菜单图标
// 权限：route.meta.roles 决定页面可达性，item.perm（可选）决定该菜单项是否显示
//      两者叠加，为未来"同角色不同人看到不同菜单"留口
export const navigation = {
    teacher: [
        {
            label: '我的档案',
            items: [
                { key: 'dashboard', icon: '📊', name: '个人画像总览', to: '/teacher/dashboard' },
                { key: 'profile', icon: '👤', name: '基本信息', to: '/teacher/profile' },
                { key: 'portrait', icon: '🧑‍🏫', name: '教师画像', to: '/teacher/portrait' }
            ]
        },
        {
            label: '评价与成长',
            items: [
                { key: 'report', icon: '📋', name: '详细评价报告', to: '/teacher/report' },
                { key: 'growth', icon: '📈', name: '成长趋势分析', to: '/teacher/growth' },
                { key: 'data', icon: '🏆', name: '教科研', to: '/teacher/data' }
            ]
        }
    ],

    dept: [
        {
            label: '部门概览',
            items: [
                { key: 'dashboard', icon: '📊', name: '部门师资大盘', to: '/dept/dashboard' },
                { key: 'teachers', icon: '👥', name: '教师画像查询', to: '/dept/teachers' },
                { key: 'warnings', icon: '⚠️', name: '预警人员清单', to: '/dept/warnings' },
                { key: 'analysis', icon: '📉', name: '维度短板分析', to: '/dept/analysis' },
                { key: 'export', icon: '📤', name: '报表导出', to: '/dept/export' }
            ]
        },
        {
            label: '审核与维护',
            items: [
                { key: 'maintain', icon: '🛠️', name: '数据维护', to: '/dept/maintain' },
                { key: 'directory', icon: '🗂️', name: '教师信息', to: '/dept/directory' }
            ]
        },
        {
            label: '归档',
            items: [{ key: 'archive', icon: '📁', name: '历史档案', to: '/dept/archive' }]
        }
    ],

    // 人事管理员：审核 + 只读查询 + 看板，不放数据维护与系统管理
    hr: [
        {
            label: '审核',
            items: [
                { key: 'audit', icon: '✅', name: '审核中心', to: '/hr/audit', perm: 'achievement:audit' }
            ]
        },
        {
            label: '查询',
            items: [
                { key: 'teachers', icon: '🔍', name: '教师档案查询', to: '/hr/teachers', perm: 'profile:read' }
            ]
        },
        {
            label: '看板',
            items: [
                { key: 'dashboard', icon: '📊', name: '师资总览', to: '/hr/dashboard', perm: 'dashboard:read' }
            ]
        }
    ],

    admin: [
        {
            label: '全校概览',
            items: [
                { key: 'dashboard', icon: '📊', name: '全校师资总看板', to: '/admin/dashboard' },
                { key: 'compare', icon: '📊', name: '部门对比分析', to: '/admin/compare' },
                { key: 'growth', icon: '📈', name: '成长分析', to: '/admin/growth' },
                { key: 'teachers', icon: '🔍', name: '个体画像抽查', to: '/admin/teachers' },
                { key: 'warnings', icon: '⚠️', name: '全校预警总览', to: '/admin/warnings' }
            ]
        },
        {
            label: '审核与维护',
            items: [
                { key: 'audit', icon: '✅', name: '审核中心', to: '/admin/audit' },
                { key: 'maintain', icon: '🛠️', name: '数据维护', to: '/admin/maintain' },
                { key: 'system', icon: '⚙️', name: '系统管理', to: '/admin/system' }
            ]
        }
    ]
}

/** 校级管理员的「设置」面板：全局低频页面收纳在此 */
export const adminSettings = [
    { key: 'logs', icon: '📝', name: '操作日志', desc: '接口操作留痕与审计追溯', to: '/admin/logs' },
    { key: 'archive', icon: '📁', name: '历史档案', desc: '全校教师画像汇总归档', to: '/admin/archive' }
]
