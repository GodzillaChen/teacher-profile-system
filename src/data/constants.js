// @author skye17
// 系统基础选项常量：与教师真实数据（sql/import_teachers.sql，源自 Excel）保持一致
// 搜索区筛选和教师信息弹窗的下拉框统一从这里取值，改一处即可全局生效
// 注意：部门名称已改为动态配置（t_dept 表 + /api/depts），全站下拉框统一用
//       store.deptList（登录后从后端拉取，部门管理页改名后自动刷新），不再写死在这里

/** 教师序列职称：Excel 出现的 助理讲师/小教高级/讲师/副教授 + 常规的 助教/教授 */
export const titles = ['助教', '助理讲师', '讲师', '副教授', '教授', '小教高级']

/** 最高学历：Excel 出现 本科/研究生（研究生与硕士博士研究生并列保留） */
export const educations = ['博士研究生', '硕士研究生', '研究生', '本科', '专科']

/** 教师资格证类型：Excel"教师资格证类型"列出现的取值（简称） */
export const certTypes = ['高等学校', '中等职业学校', '高级中学', '初级中学', '无']

/** 学位 */
export const degrees = ['博士', '硕士', '学士', '无']

/** 学习性质 */
export const studyTypes = ['全日制', '非全日制']

/** 职工属性 */
export const employStatuses = ['在职', '挂职', '外聘', '离职']

/** 岗位大类：专任教师 / 兼课教师 */
export const postCategories = ['专任教师', '兼课教师']

/** 教师类型：公共教师 / 专业教师 */
export const teacherTypes = ['公共教师', '专业教师']

/** 政治面貌 */
export const politicals = ['中共党员', '中共预备党员', '共青团员', '群众', '民主党派']

// ============================================================
// 以下为纯前端配置（不依赖后端）：菜单与角色名
// （原放在 mock.js，mock.js 删除后统一收敛到本文件）
// ============================================================

/** 菜单配置：按角色分三套菜单，key 与 MainLayout.vue 中 pageMap 的页面组件一一对应 */
export const menuConfig = {
    teacher: [
        { key: 'dashboard', name: '个人画像总览', icon: '📊' },
        { key: 'profile', name: '基本信息', icon: '👤' },
        { key: 'portrait', name: '教师画像', icon: '🧑‍🏫' },
        { key: 'report', name: '详细评价报告', icon: '📋' },
        { key: 'growth', name: '成长趋势分析', icon: '📈' },
        { key: 'data', name: '教科研', icon: '🏆' }
    ],
    dept: [
        { key: 'deptDashboard', name: '部门师资大盘', icon: '📊' },
        { key: 'deptTeacher', name: '教师画像查询', icon: '👥' },
        { key: 'deptWarning', name: '预警人员清单', icon: '⚠️' },
        { key: 'deptAnalyze', name: '维度短板分析', icon: '📉' },
        { key: 'deptExport', name: '报表导出', icon: '📤' },
        { key: 'deptAudit', name: '审核中心', icon: '✅' },
        { key: 'dataMaintain', name: '数据维护', icon: '🛠️' },
        { key: 'deptTeacherInfo', name: '教师信息', icon: '🗂️' },
        { key: 'history', name: '历史档案', icon: '📁' }
    ],
    admin: [
        { key: 'adminDashboard', name: '全校师资总看板', icon: '📊' },
        { key: 'adminCompare', name: '部门对比分析', icon: '📊' },
        { key: 'adminGrowth', name: '成长分析', icon: '📈' },
        { key: 'adminTeacher', name: '个体画像抽查', icon: '🔍' },
        { key: 'adminWarning', name: '全校预警总览', icon: '⚠️' },
        { key: 'adminAudit', name: '审核中心', icon: '✅' },
        { key: 'dataMaintain', name: '数据维护', icon: '🛠️' },
        { key: 'adminSystem', name: '系统管理', icon: '⚙️' }
        // 操作日志（adminLog）与历史档案（history）已移入顶栏「设置」入口，
        // 见 MainLayout.vue 的 settingsItems；页面组件仍保留在 pageMap 中
    ]
}

/** 角色英文标识 → 中文角色名 */
export const roleNameMap = { teacher: '青年教师', dept: '部门管理者', admin: '校级管理者' }
