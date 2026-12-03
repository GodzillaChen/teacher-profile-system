// @author skye17
// axios 公共实例：所有 api 模块（teacher/user/meta...）共用这一份
// 作用：
//   1. 请求路径统一写相对路径 /api/...，由 Vite 代理（见 vite.config.js server.proxy）转发到 8080
//   2. 请求拦截器自动携带登录 token：Authorization: Bearer <token>
//   3. 响应拦截器把后端 { code, message, data } 拆开：
//      - 业务成功（code=200）：直接把 data 交给调用方，省得每处都写 .data.data
//      - 登录失效（code=401）：清掉本地登录态，App.vue 自动退回登录页
//      - 业务失败（code≠200，如"工号已存在"）：把后端提示语抛给页面 catch
//      - 网络失败（后端没启动等）：抛统一的友好提示
import axios from 'axios'
import { store } from '../store.js'

const TOKEN_KEY = 'tp_token'
const USER_KEY = 'tp_user'

const http = axios.create({ timeout: 10000 })

// 请求拦截器：登录后每个请求都自动带上 token，页面组件无需关心
http.interceptors.request.use(config => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) {
        config.headers.Authorization = `Bearer ${token}`
    }
    return config
})

// 登录失效统一处理：清掉本地 token / 用户信息，App.vue 检测到 currentUser 为空后切回登录页
function clearSession() {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    store.token = ''
    store.currentUser = null
    store.currentMenu = ''
}

http.interceptors.response.use(
    resp => {
        const body = resp.data
        if (body.code === 401) {
            clearSession()
            return Promise.reject(new Error(body.message || '登录已失效，请重新登录'))
        }
        if (body.code !== 200) {
            // 业务失败：后端 message 是给人看的提示语，直接透传
            return Promise.reject(new Error(body.message || '操作失败'))
        }
        return body.data // 业务成功：只把 data 交给调用方
    },
    error => {
        // 后端若以 HTTP 401 返回（如非统一 Result 结构），同样按登录失效处理
        if (error.response && error.response.status === 401) {
            clearSession()
            return Promise.reject(new Error('登录已失效，请重新登录'))
        }
        return Promise.reject(new Error('网络异常，请确认后端服务已启动'))
    }
)

export default http
