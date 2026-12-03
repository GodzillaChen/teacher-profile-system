// @author skye17
// 课时汇总接口：每月课时查询 + Excel 导入 + 模板下载
import http from './http.js'

/** 查询某教师某年度的每月课时（含预警） */
export function getMonthlyHours(empNo, year) {
    return http.get(`/api/monthly-hours/emp-no/${empNo}`, { params: year ? { year } : {} })
}

/** Excel 导入（FormData：file） */
export function importMonthlyHours(formData, operatorId, year) {
    return http.post('/api/monthly-hours/import', formData, {
        params: { operatorId, year },
        headers: { 'Content-Type': 'multipart/form-data' }
    })
}

/** 导入模板下载地址（附带 token，浏览器直接打开时同样能通过鉴权） */
export function monthlyHoursTemplateUrl() {
    const token = localStorage.getItem('tp_token') || ''
    return `/api/monthly-hours/template?token=${encodeURIComponent(token)}`
}
