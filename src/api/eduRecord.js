// @author skye17
// 继续教育记录接口封装：教师上报 + 二级权限审核 + PDF 凭证
import http from './http.js'

/** 查询某教师的继续教育记录（后端按操作人校验归属：校级全校 / 部门管理者本部门 / 教师本人） */
export function listMyEduRecords(empNo, operatorId) {
    return http.get(`/api/edu-records/emp-no/${empNo}`, { params: { operatorId } })
}

/** 管理端查询（operatorId 必传，后端按角色做部门隔离） */
export function listEduRecords(params) {
    return http.get('/api/edu-records', { params })
}

/** 教师上报（FormData：字段 + files[]） */
export function addEduRecord(formData) {
    return http.post('/api/edu-records', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
}

/** 教师修改文字字段（仅待审核） */
export function updateEduRecord(id, data) {
    return http.put(`/api/edu-records/${id}`, data)
}

/** 教师删除（仅待审核） */
export function deleteEduRecord(id, empNo) {
    return http.delete(`/api/edu-records/${id}`, { params: { empNo } })
}

/** 审核通过（部门管理者/校级） */
export function auditEduRecord(id, operatorId) {
    return http.put(`/api/edu-records/${id}/audit`, null, { params: { operatorId } })
}

/** 审核驳回：记录原因，教师可修改后重新提交 */
export function rejectEduRecord(id, reason) {
    return http.put(`/api/edu-records/${id}/reject`, { reason })
}

/** 附件列表（后端按操作人校验归属） */
export function listEduFiles(id, operatorId) {
    return http.get(`/api/edu-records/${id}/files`, { params: { operatorId } })
}

/** 追加 PDF */
export function addEduFiles(id, empNo, formData) {
    return http.post(`/api/edu-records/${id}/files`, formData, {
        params: { empNo },
        headers: { 'Content-Type': 'multipart/form-data' }
    })
}

/** 删除单个附件 */
export function deleteEduFile(id, fileId, empNo) {
    return http.delete(`/api/edu-records/${id}/files/${fileId}`, { params: { empNo } })
}

/** PDF 下载地址（附带 token，后端校验归属；<a href> 无法带请求头） */
export function eduFileDownloadUrl(fileId) {
    const token = localStorage.getItem('tp_token') || ''
    return `/api/edu-records/files/${fileId}/download?token=${encodeURIComponent(token)}`
}
