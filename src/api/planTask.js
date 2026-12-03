// @author skye17
// 教师计划任务 - API 封装
// 后端数据表 t_plan_task：年度继续教育任务清单（教师自助填写：名称/计划完成时间/状态）
import http from './http.js'

/**
 * 查询某位教师的计划任务（按截止时间升序）
 * @param {string} empNo 教师工号
 * @returns {Promise<Array<{empNo:string,title:string,deadline:string,status:string}>>}
 */
export function listPlanTasks(empNo) {
    return http.get(`/api/plan-tasks/emp-no/${empNo}`)
}

/**
 * 新增计划任务（教师自助填写）
 * @param {{empNo:string, title:string, deadline:string, status:string}} data
 */
export function addPlanTask(data) {
    return http.post('/api/plan-tasks', data)
}

/**
 * 修改计划任务（名称/计划完成时间/状态；只能改自己的任务）
 * @param {number} id 任务主键
 * @param {{empNo:string, title:string, deadline:string, status:string}} data
 */
export function updatePlanTask(id, data) {
    return http.put(`/api/plan-tasks/${id}`, data)
}

/**
 * 删除计划任务（只能删自己的任务）
 * @param {number} id    任务主键
 * @param {string} empNo 教师工号
 */
export function deletePlanTask(id, empNo) {
    return http.delete(`/api/plan-tasks/${id}`, { params: { empNo } })
}
