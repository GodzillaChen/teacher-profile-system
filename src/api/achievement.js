// @author skye17
// 教科研成果 - API 封装
// 教师端：查询/填报/修改/删除自己的成果（已审核锁定）
// 管理端：按部门/状态/大类查询 + 审核通过
import http from './http.js'

/**
 * 查询某教师的成果（后端按操作人校验归属：校级全校 / 部门管理者本部门 / 教师本人）
 * @param {string} empNo      目标教师工号
 * @param {string} operatorId 操作人登录账号
 */
export function listMyAchievements(empNo, operatorId) {
    return http.get(`/api/achievements/emp-no/${empNo}`, { params: { operatorId } })
}

/**
 * 管理端查询（部门端传本部门名，校级不传 dept 查全校）
 * @param {{dept?:string, status?:string, category?:string}} params 可选筛选条件
 */
export function listAchievements(params) {
    return http.get('/api/achievements', { params })
}

/**
 * 教师填报新成果（multipart 表单：成果字段 + 多份 PDF 资料，默认待审核）
 * @param {FormData} formData 含 empNo/category/type/subType/title/content/achieveDate 及 files[] 文件
 */
export function addAchievement(formData) {
    return http.post('/api/achievements', formData)
}

/**
 * 教师修改自己的成果文字字段（仅待审核可改，不涉及附件）
 * @param {number} id   成果主键
 * @param {object} data {empNo,category,type,subType?,title,content?,achieveDate?}
 */
export function updateAchievement(id, data) {
    return http.put(`/api/achievements/${id}`, data)
}

/**
 * 教师删除自己的成果（仅待审核可删，级联删附件）
 * @param {number} id    成果主键
 * @param {string} empNo 教师工号
 */
export function deleteAchievement(id, empNo) {
    return http.delete(`/api/achievements/${id}`, { params: { empNo } })
}

/**
 * 审核通过（校级审全校，部门管理者审本部门）
 * @param {number} id         成果主键
 * @param {string} operatorId 操作人登录工号
 */
export function auditAchievement(id, operatorId) {
    return http.put(`/api/achievements/${id}/audit`, null, { params: { operatorId } })
}

/**
 * 审核驳回：记录原因，教师可修改后重新提交
 * @param {number} id     成果主键
 * @param {string} reason 驳回原因
 */
export function rejectAchievement(id, reason) {
    return http.put(`/api/achievements/${id}/reject`, { reason })
}

/**
 * 查询某成果的全部附件（后端按操作人校验归属）
 * @param {number} achievementId 成果主键
 * @param {string} operatorId    操作人登录账号
 */
export function listFiles(achievementId, operatorId) {
    return http.get(`/api/achievements/${achievementId}/files`, { params: { operatorId } })
}

/**
 * 教师为「待审核」成果追加 PDF 资料
 * @param {number} achievementId 成果主键
 * @param {string} empNo         教师工号
 * @param {FormData} formData    含 files[] 文件
 */
export function addFiles(achievementId, empNo, formData) {
    return http.post(`/api/achievements/${achievementId}/files?empNo=${encodeURIComponent(empNo)}`, formData)
}

/**
 * 教师删除「待审核」成果的某个附件（至少保留一份）
 * @param {number} achievementId 成果主键
 * @param {number} fileId        附件主键
 * @param {string} empNo         教师工号
 */
export function deleteFile(achievementId, fileId, empNo) {
    return http.delete(`/api/achievements/${achievementId}/files/${fileId}`, { params: { empNo } })
}

/**
 * 附件下载地址（浏览器直接打开/下载）
 * 浏览器 <a href> 无法自定义请求头，因此把 token 放在查询参数上，后端拦截器支持该兜底方式
 * @param {number} fileId 附件主键
 */
export function fileDownloadUrl(fileId) {
    const token = localStorage.getItem('tp_token') || ''
    return `/api/achievements/files/${fileId}/download?token=${encodeURIComponent(token)}`
}
