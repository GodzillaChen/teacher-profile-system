// axios http 拦截器单测
// 用 vi.doMock 避免 hoisting：vi.doMock 在动态 import 时才执行 factory
import { describe, it, expect, beforeEach, vi } from 'vitest'

let reqHandler, resFulfilled, resRejected

vi.doMock('axios', () => {
    // axios.create() 每次调用都应该返回同一个实例
    // 因为 http.js 模块只在首次 import 时 create 一次
    const instance = {
        interceptors: {
            request: { use: (fn) => { reqHandler = fn } },
            response: {
                use: (fulfilled, rejected) => {
                    resFulfilled = fulfilled
                    resRejected = rejected
                }
            }
        }
    }
    return {
        default: {
            create: () => instance,
            interceptors: instance.interceptors
        }
    }
})

// await import 触发 vi.doMock factory → axios.create() 被 http.js 调用 → 拦截器注册
const { ApiError, TOKEN_KEY } = await import('@/api/http')

describe('http interceptors', () => {
    beforeEach(() => {
        localStorage.clear()
        // 注意：不要清空 reqHandler/resFulfilled/resRejected
        // 它们是 http.js import 时一次性注册的拦截器函数，全程不变
    })

    describe('request interceptor', () => {
        it('有 token 时加 Authorization 头', () => {
            localStorage.setItem(TOKEN_KEY, 'tk-abc')
            const config = { headers: {} }
            reqHandler(config)
            expect(config.headers.Authorization).toBe('Bearer tk-abc')
        })

        it('无 token 时不加头', () => {
            const config = { headers: {} }
            reqHandler(config)
            expect(config.headers.Authorization).toBeUndefined()
        })
    })

    describe('response interceptor — fulfilled', () => {
        it('业务码非 200 时抛 ApiError', async () => {
            const resp = { data: { code: 403, message: '无权限' } }
            let caught
            try { await resFulfilled(resp) } catch (e) { caught = e }
            expect(caught).toBeInstanceOf(ApiError)
            expect(caught.code).toBe(403)
            expect(caught.message).toBe('无权限')
        })

        it('业务码 401 时 dispatch auth:expired', async () => {
            const spy = vi.fn()
            window.addEventListener('auth:expired', spy)

            const resp = { data: { code: 401, message: '登录已失效' } }
            try { await resFulfilled(resp) } catch {}

            expect(spy).toHaveBeenCalled()
            expect(spy.mock.calls[0][0]).toBeInstanceOf(CustomEvent)
            expect(spy.mock.calls[0][0].type).toBe('auth:expired')

            window.removeEventListener('auth:expired', spy)
        })

        it('正常响应直接解包 response.data.data', () => {
            const resp = { data: { code: 200, message: 'ok', data: { name: '张' } } }
            // http.js fulfilled 拦截器正常路径是 return body.data（同步值），vitest 3 的 .resolves 不接受非 Promise
            expect(resFulfilled(resp)).toEqual({ name: '张' })
        })

        it('非统一结构（缺 code 字段）原样返回', () => {
            const resp = { data: 'raw string' }
            expect(resFulfilled(resp)).toBe('raw string')
        })
    })

    describe('response interceptor — rejected（HTTP 层）', () => {
        it('HTTP 401 时 dispatch auth:expired 并 reject ApiError(401)', async () => {
            const spy = vi.fn()
            window.addEventListener('auth:expired', spy)

            const err = { response: { status: 401, data: {} } }
            let caught
            try { await resRejected(err) } catch (e) { caught = e }
            expect(caught).toBeInstanceOf(ApiError)
            expect(caught.code).toBe(401)

            expect(spy).toHaveBeenCalled()
            window.removeEventListener('auth:expired', spy)
        })

        it('后端已返回结构化错误时透传 message', async () => {
            const err = { response: { status: 500, data: { message: '数据库崩了' } } }
            let caught
            try { await resRejected(err) } catch (e) { caught = e }
            expect(caught).toBeInstanceOf(ApiError)
            expect(caught.message).toBe('数据库崩了')
        })

        it('网络完全不通时用默认文案', async () => {
            const err = { message: 'Network Error' }
            let caught
            try { await resRejected(err) } catch (e) { caught = e }
            expect(caught).toBeInstanceOf(ApiError)
            expect(caught.code).toBe(0)
        })
    })
})
