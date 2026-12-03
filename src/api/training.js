// @author skye17
// 教师培训画像 - API 封装
// 后端数据表 t_training / t_hour_target：培训记录 + 年度学时目标
import http from './http.js'

/**
 * 查询某位教师的培训画像聚合数据
 * 一次返回：年份对比序列、培训概览、学时汇总、分类汇总、成长轨迹
 * @param {string} empNo 教师工号
 * @returns {Promise<object>} 结构与后端 TrainingProfileDTO 一致
 */
export function getTrainingProfile(empNo) {
    return http.get(`/api/trainings/emp-no/${empNo}`)
}

/** 查询某位教师的原始培训记录（数据维护页列表） */
export function listTrainingRecords(empNo) {
    return http.get(`/api/trainings/emp-no/${empNo}/records`)
}

/** 新增培训记录（校级 / 本部门管理者） */
export function addTraining(data) {
    return http.post('/api/trainings', data)
}

/** 修改培训记录 */
export function updateTraining(id, data) {
    return http.put(`/api/trainings/${id}`, data)
}

/** 删除培训记录 */
export function deleteTraining(id) {
    return http.delete(`/api/trainings/${id}`)
}
