// @author skye17
// 展示层格式化：等级、状态、百分比等口径集中在这里，
// 避免同一个"预警等级"在五个页面里各写一套判断

/** 百分比：保留一位小数，分母为 0 时返回 0.0% */
export function pct(part, total) {
    const t = Number(total) || 0
    if (!t) return '0.0%'
    return ((Number(part) || 0) / t * 100).toFixed(1) + '%'
}

/** 综合等级 → 标签类型（与后端口径一致：>=85 优秀 / >=70 良好 / 其余待提升） */
export function levelType(level) {
    if (level === '优秀') return 'ok'
    if (level === '待提升') return 'danger'
    if (level === '良好') return 'navy'
    return 'muted'
}

/** 预警等级（后端标识）→ 中文与标签类型 */
export const warnLevelMap = {
    heavy: { text: '重度预警', type: 'danger' },
    medium: { text: '中度预警', type: 'warn' },
    light: { text: '轻度预警', type: 'navy' }
}

export function warnLevel(level) {
    return warnLevelMap[level] || { text: level || '-', type: 'muted' }
}

/** 审核状态 → 标签类型 */
export function auditType(status) {
    if (status === '已审核') return 'ok'
    if (status === '已驳回') return 'danger'
    return 'warn'
}

/** 角色英文标识 → 中文名 */
export const roleNameMap = { teacher: '青年教师', dept: '部门管理者', hr: '人事管理员', admin: '校级管理者' }

export function roleName(role) {
    return roleNameMap[role] || role || '-'
}

/**
 * 审核人展示：历史已审核记录没有留痕（改造前审核的），显示「历史审核（未留痕）」而不是空白
 * 待审核/已驳回重新提交后，业务表保留"最近一次审核人"，仍按有值展示
 */
export function auditByText(row) {
    if (!row) return '-'
    if (!row.auditByRole) return row.status === '已审核' ? '历史审核（未留痕）' : '-'
    return `${roleName(row.auditByRole)} · ${row.auditBy || '-'}`
}

/** 时间：后端 LocalDateTime 的 ISO 串 → 可读文本 */
export function formatTime(value) {
    return value ? String(value).replace('T', ' ').slice(0, 19) : '-'
}

/** 数字：null/undefined 统一显示为短横线 */
export function dash(value, suffix = '') {
    return value === null || value === undefined || value === '' ? '-' : `${value}${suffix}`
}
