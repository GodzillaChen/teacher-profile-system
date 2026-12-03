// @author skye17
// 部门字典 - API 封装层（全站下拉框数据源 + 部门管理页增删改）
// 接口对应后端 DeptController，响应格式处理见 http.js
import http from './http.js'

/** 查询部门名称数组（按 sort 升序）：全站下拉框数据源，后端带 Redis 缓存 */
export function listDeptNames() {
    return http.get('/api/depts/names')
}

/** 查询全部部门（含主键 id）：部门管理页列表 */
export function listDepts() {
    return http.get('/api/depts')
}

/** 新增部门（仅校级管理员可操作） */
export function addDept(name, operatorId) {
    return http.post('/api/depts', { name, operatorId })
}

/** 部门改名（仅校级管理员；后端同步更新教师档案与账号里的部门字段） */
export function renameDept(id, name, operatorId) {
    return http.put(`/api/depts/${id}`, { name, operatorId })
}

/** 删除部门（仅校级管理员；仍有教师/账号引用时后端会拒绝） */
export function deleteDept(id, operatorId) {
    return http.delete(`/api/depts/${id}`, { data: { operatorId } })
}

/** 设置部门管理员（仅校级管理员；该部门原管理员自动降级为普通教师） */
export function setDeptManager(id, userId, operatorId) {
    return http.put(`/api/depts/${id}/manager`, { userId, operatorId })
}

/**
 * 部门统计聚合：教师数、五维平均（本部门 vs 全校）、等级分布、预警清单、教师明细
 * 部门端大盘/预警/短板/导出四个页面共用的数据源（后端带 Redis 缓存）
 * @param {string} dept 部门名称
 */
export function getDeptStats(dept) {
    return http.get('/api/dept/stats', { params: { dept } })
}

/**
 * 某教师的全校 / 部门排名（教师端个人总览使用）
 * @param {string} empNo 教师工号
 * @returns {Promise<{empNo:string, school:{rank:number,total:number}, dept:{rank:number,total:number,name:string}}>}
 */
export function getTeacherRank(empNo) {
    return http.get(`/api/dept/rank/emp-no/${empNo}`)
}
