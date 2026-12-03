// @author skye17
// 教师信息管理 - API 封装层
// 作用：把"调哪个接口、传什么参数"集中在一个文件里，
// 页面组件只调用 listTeachers/addTeacher 等方法，不直接接触 axios
// axios 公共实例（含响应拦截）在 http.js，此处只声明接口清单
import http from './http.js'

/**
 * 分页查询教师列表
 * @param {{pageNum:number, pageSize:number, keyword?:string, dept?:string, title?:string, education?:string}} params
 * @returns {Promise<{records:Array, total:number, pages:number, current:number}>}
 */
export function listTeachers(params) {
    return http.get('/api/teachers', { params })
}

/** 新增教师（仅校级管理员；operatorId 由后端校验权限） */
export function addTeacher(data, operatorId) {
    return http.post('/api/teachers', data, { params: { operatorId } })
}

/**
 * 编辑教师（按 id 更新）
 * operatorId：操作人登录工号，后端据此校验角色——
 *   岗位大类 / 教师类型 仅校级（admin）与部门管理者（dept）可修改
 */
export function updateTeacher(id, data, operatorId) {
    return http.put(`/api/teachers/${id}`, data, { params: operatorId ? { operatorId } : {} })
}

/** 删除教师（仅校级管理员；operatorId 由后端校验权限） */
export function deleteTeacher(id, operatorId) {
    return http.delete(`/api/teachers/${id}`, { params: { operatorId } })
}

/** 按工号查询教师完整档案（"基本信息"页用，账号通过 empNo 关联教师档案） */
export function getTeacherByEmpNo(empNo) {
    return http.get(`/api/teachers/emp-no/${empNo}`)
}

/**
 * Excel 批量导入教师（仅校级管理员）
 * @param {FormData} formData 含 file
 */
export function importTeachers(formData) {
    return http.post('/api/teachers/import', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
    })
}

/** 导入模板下载地址（附带 token，浏览器直接打开时同样能通过鉴权） */
export function teacherTemplateUrl() {
    const token = localStorage.getItem('tp_token') || ''
    return `/api/teachers/template?token=${encodeURIComponent(token)}`
}
