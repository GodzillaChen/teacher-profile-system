// @author skye17
// 成长分析 - API 封装层
// 教师端：个人纵向趋势（本人综合分逐期）+ 全校 / 同入职年份对比 + 各维度环比
// 管理端：全校横向对比（按入职年份分组）
import http from './http.js'

/** 教师个人成长分析（GET /api/growth/emp-no/{empNo}） */
export function getEmpGrowth(empNo) {
    return http.get(`/api/growth/emp-no/${empNo}`)
}

/** 全校横向对比：按入职年份分组（GET /api/growth/employ-years） */
export function getEmployYearGrowth() {
    return http.get('/api/growth/employ-years')
}
