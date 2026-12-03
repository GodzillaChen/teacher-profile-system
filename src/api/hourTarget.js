// @author skye17
// 年度学时目标 - API 封装
// 后端数据表 t_hour_target：每位教师每年每个学时分类一条目标
import http from './http.js'

/**
 * 查询某教师的年度学时目标
 * @param {string} empNo 教师工号
 * @param {number} [year] 年度，不传返回全部年度
 */
export function listHourTargets(empNo, year) {
    return http.get(`/api/hour-targets/emp-no/${empNo}`, { params: year ? { year } : {} })
}

/** 新增学时目标：{ empNo, year, category, targetHours } */
export function addHourTarget(data) {
    return http.post('/api/hour-targets', data)
}

/** 修改学时目标 */
export function updateHourTarget(id, data) {
    return http.put(`/api/hour-targets/${id}`, data)
}

/** 删除学时目标 */
export function deleteHourTarget(id) {
    return http.delete(`/api/hour-targets/${id}`)
}
