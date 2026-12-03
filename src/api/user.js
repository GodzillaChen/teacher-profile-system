// @author skye17
// 账号相关 - API 封装层（登录 + 账号管理）
// 接口对应后端 AuthController / UserController，响应格式处理见 http.js
import http from './http.js'

/**
 * 登录：校验通过返回 { token, user }，user 为脱敏后的账号信息（含 role 角色和 empNo 关联工号）
 * @param {{userId:string, password:string}} data
 * @returns {Promise<{token:string, user:{userId:string, name:string, dept:string, role:string, empNo:string|null, status:number}}>}
 */
export function login(data) {
    return http.post('/api/auth/login', data)
}

/** 退出登录：注销服务端 token（旧 token 立即失效） */
export function logout() {
    return http.post('/api/auth/logout')
}

/**
 * 修改当前登录账号密码
 * @param {{oldPassword:string, newPassword:string}} data
 */
export function changePassword(data) {
    return http.post('/api/auth/change-password', data)
}

/** 查询全部账号（已脱敏，不含密码）：账号管理页表格数据源 */
export function listUsers() {
    return http.get('/api/users')
}

/** 新增账号（仅校级管理员；operatorId 由后端校验权限） */
export function addUser(data, operatorId) {
    return http.post('/api/users', data, { params: { operatorId } })
}

/**
 * 修改账号角色权限（三级权限规则：仅校级管理员可操作，且目标只能是下面两级）
 * @param {string} userId     被修改的账号工号
 * @param {string} role       目标角色 dept/teacher
 * @param {string} operatorId 操作人工号（后端校验必须是 admin）
 */
export function updateUserRole(userId, role, operatorId) {
    return http.put(`/api/users/${userId}/role`, { operatorId, role })
}

/**
 * 启用 / 停用账号（仅校级管理员可操作）
 * @param {string} userId     被修改的账号工号
 * @param {number} status     1 正常 / 0 停用
 * @param {string} operatorId 操作人工号（后端校验必须是 admin）
 */
export function updateUserStatus(userId, status, operatorId) {
    return http.put(`/api/users/${userId}/status`, { operatorId, status })
}
