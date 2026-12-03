// @author skye17
// 教师能力评分 - API 封装
// 后端数据表 t_score：每人每学期每维度一条评分记录
import http from './http.js'

/**
 * 查询某位教师的各维度得分
 * @param {string} empNo 教师工号
 * @param {string} [period] 评价周期（如 2025-2026-2），不传则返回该教师全部周期
 * @returns {Promise<Array<{empNo:string, dimName:string, score:number, period:string}>>}
 */
export function listScores(empNo, period) {
    return http.get(`/api/scores/emp-no/${empNo}`, { params: period ? { period } : {} })
}

/**
 * 保存手工评分（同一教师 + 维度 + 周期覆盖）
 * @param {{empNo:string, dimName:string, score:number, period:string}} data
 */
export function saveManualScore(data) {
    return http.post('/api/scores/manual', data)
}

/** 修改手工评分：只改分数 */
export function updateManualScore(id, score) {
    return http.put(`/api/scores/manual/${id}`, { score })
}

/** 删除手工评分（该维度回到规则计算） */
export function deleteManualScore(id) {
    return http.delete(`/api/scores/manual/${id}`)
}
