// @author skye17
// 操作日志接口：管理端分页查询 + 操作类型下拉项
import http from './http.js'

export function listOperationLogs(params) {
    return http.get('/api/operation-logs', { params })
}

export function listLogActions() {
    return http.get('/api/operation-logs/actions')
}
