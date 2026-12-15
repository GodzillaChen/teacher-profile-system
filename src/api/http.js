// @author skye17
// axios 公共实例：所有 api 模块共用
// 约定：后端统一返回 { code, message, data }，这里把 data 拆出来直接给调用方，
//      失败时抛 ApiError（带业务码与可读文案），页面只需 try/catch 一次
import axios from 'axios'

export const TOKEN_KEY = 'tp_token'
export const USER_KEY = 'tp_user'

export class ApiError extends Error {
    constructor(message, code = 0) {
        super(message)
        this.name = 'ApiError'
        this.code = code
    }
}

const http = axios.create({ timeout: 15000 })

// 请求：自动带上登录 token，页面不需要关心鉴权头
http.interceptors.request.use(config => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) config.headers.Authorization = `Bearer ${token}`
    return config
})

// 登录失效统一广播：由 App.vue 监听后清理登录态并跳转登录页，
// 避免 http 层直接依赖 store / router 造成循环引用
function expireSession() {
    window.dispatchEvent(new CustomEvent('auth:expired'))
}

http.interceptors.response.use(
    resp => {
        const body = resp.data
        // 非统一结构（如文件流）原样返回
        if (!body || typeof body.code !== 'number') return body
        if (body.code === 401) {
            expireSession()
            return Promise.reject(new ApiError(body.message || '登录已失效，请重新登录', 401))
        }
        if (body.code !== 200) {
            return Promise.reject(new ApiError(body.message || '操作失败', body.code))
        }
        return body.data
    },
    error => {
        if (error.response && error.response.status === 401) {
            expireSession()
            return Promise.reject(new ApiError('登录已失效，请重新登录', 401))
        }
        // 后端已返回结构化错误时优先用它的文案
        const msg = error.response?.data?.message
        return Promise.reject(new ApiError(msg || '网络异常，请稍后重试', 0))
    }
)

export default http
