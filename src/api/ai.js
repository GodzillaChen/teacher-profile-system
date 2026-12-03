// @author skye17
// AI 能力点评 - API 封装
// 后端默认走规则引擎（离线即时返回）；配置了 ai.api-key 后自动切换为大模型，调用失败自动回退
import http from './http.js'

/**
 * 生成教师能力点评
 * @param {{empNo:string, name:string, dept:string, title:string, teachYears:number,
 *          dimensions:Array<{name:string, score:number}>}} data
 * @returns {Promise<{mode:string, overview:string, strengths:string[], weaknesses:string[], suggestions:string[]}>}
 */
export function summarizeTeacher(data) {
    // 大模型模式响应较慢，单独放宽超时（默认 10 秒不够）
    return http.post('/api/ai/summary', data, { timeout: 60000 })
}

/**
 * 对话式点评：围绕某位教师的能力画像提问，支持多轮追问
 * @param {{empNo:string, name:string, dept:string, title:string, teachYears:number,
 *          dimensions:Array<{name:string, score:number}>,
 *          history:Array<{role:string, content:string}>, question:string}} data
 * @returns {Promise<{mode:string, answer:string}>}
 */
export function chatTeacher(data) {
    return http.post('/api/ai/chat', data, { timeout: 60000 })
}
