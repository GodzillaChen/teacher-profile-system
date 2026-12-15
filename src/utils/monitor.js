// @author skye17
// 前端监控：错误捕获 + 性能采集 + 上报占位
//
// 设计要点：
//   - 所有采集只做轻量记录（数组 + PerformanceObserver），不阻塞主线程
//   - 统一挂到 window.__monitor 下，dev 时控制台可见，生产静默
//   - report() 先 console.log + localStorage 存历史，后端上报接口补齐后替换
//   - 最大上限：errors/perf 各 200 条，避免长时间运行内存泄漏
//
// 用法（main.js）：
//   import { initMonitor } from '@/utils/monitor'
//   initMonitor({ app, router })

const MAX_BUFFER = 200
const STORAGE_KEY = 'tp_monitor_history'
const isDev = import.meta.env.DEV

/** 安全 JSON 序列化：错误对象 message 外的 stack 可能含不可序列化字段 */
function safeStringify(obj) {
    try { return JSON.stringify(obj) } catch (e) { return String(obj) }
}

/** 裁剪 buffer 到 MAX_BUFFER，保留最新 */
function pushRing(buffer, item) {
    buffer.push(item)
    if (buffer.length > MAX_BUFFER) buffer.splice(0, buffer.length - MAX_BUFFER)
}

export function initMonitor({ app, router } = {}) {
    // ---------- 初始化 window.__monitor ----------
    const monitor = window.__monitor = {
        errors: [],      // { type, message, stack, url, ts }
        perf: [],        // { type, name, value, ts }
        reports: [],     // 已上报快照（开发期查看用）
        initTs: Date.now()
    }

    // ---------- 错误捕获 ----------

    // 1) 全局 JS 错误
    window.addEventListener('error', event => {
        pushRing(monitor.errors, {
            type: 'js',
            message: event.message || String(event.error),
            stack: event.error?.stack || '',
            url: event.filename || location.href,
            line: event.lineno,
            col: event.colno,
            ts: Date.now()
        })
    }, true)

    // 2) 未处理的 Promise 拒绝
    window.addEventListener('unhandledrejection', event => {
        pushRing(monitor.errors, {
            type: 'promise',
            message: event.reason?.message || String(event.reason),
            stack: event.reason?.stack || '',
            ts: Date.now()
        })
    })

    // 3) 路由错误
    if (router?.onError) {
        router.onError((err, to, from) => {
            pushRing(monitor.errors, {
                type: 'router',
                message: err?.message || String(err),
                stack: err?.stack || '',
                from: from?.fullPath,
                to: to?.fullPath,
                ts: Date.now()
            })
        })
    }

    // 4) Vue 组件错误
    if (app?.config) {
        const prev = app.config.errorHandler
        app.config.errorHandler = (err, instance, info) => {
            pushRing(monitor.errors, {
                type: 'vue',
                message: err?.message || String(err),
                stack: err?.stack || '',
                component: instance?.type?.name || instance?.type?.__name || '',
                info,
                ts: Date.now()
            })
            // 保留原有 handler 行为（如测试环境的 error 抛出）
            if (typeof prev === 'function') prev(err, instance, info)
        }
    }

    // ---------- 性能采集 ----------

    try {
        // paint: FP / FCP
        if ('PerformanceObserver' in window) {
            const paintObs = new PerformanceObserver(list => {
                for (const entry of list.getEntries()) {
                    if (entry.name === 'first-paint' || entry.name === 'first-contentful-paint') {
                        pushRing(monitor.perf, {
                            type: 'paint',
                            name: entry.name,
                            value: Math.round(entry.startTime),
                            ts: Date.now()
                        })
                    }
                }
            })
            paintObs.observe({ type: 'paint', buffered: true })
        }
    } catch (e) {
        // 某些浏览器不支持 paint 类型，静默跳过
    }

    try {
        // navigation: DOMContentLoaded / load / TTFB
        if ('PerformanceObserver' in window) {
            const navObs = new PerformanceObserver(list => {
                for (const entry of list.getEntries()) {
                    pushRing(monitor.perf, {
                        type: 'navigation',
                        name: entry.name,
                        // navigation entry 里关键时间点
                        domContentLoaded: Math.round(entry.domContentLoadedEventEnd),
                        load: Math.round(entry.loadEventEnd),
                        ttfb: Math.round(entry.responseStart - entry.requestStart),
                        duration: Math.round(entry.duration),
                        ts: Date.now()
                    })
                }
            })
            navObs.observe({ type: 'navigation', buffered: true })
        }
    } catch (e) {
        // 旧浏览器不支持，静默跳过
    }

    try {
        // longtask: > 50ms 的长任务
        if ('PerformanceObserver' in window) {
            const longObs = new PerformanceObserver(list => {
                for (const entry of list.getEntries()) {
                    if (entry.duration > 50) {
                        pushRing(monitor.perf, {
                            type: 'longtask',
                            value: Math.round(entry.duration),
                            name: entry.name || '',
                            ts: Date.now()
                        })
                    }
                }
            })
            longObs.observe({ type: 'longtask', buffered: true })
        }
    } catch (e) {
        // Safari 等还没支持 longtask，静默跳过
    }

    // ---------- dev 输出 ----------
    if (isDev) {
        const errs = monitor.errors
        const perfs = monitor.perf
        Object.defineProperty(monitor, '_reportNow', {
            value: () => report(),
            enumerable: false
        })
    }
}

/**
 * 上报采集到的错误和性能数据
 * @param {string} [endpoint] 上报地址，默认读 import.meta.env.VITE_MONITOR_ENDPOINT
 *
 * 目前：先 console.log + localStorage 存历史快照。
 * 后端补监控接口后，将 fetch 替换为真实 POST 即可，保持函数签名不变。
 */
export async function report(endpoint) {
    const ep = endpoint || import.meta.env.VITE_MONITOR_ENDPOINT
    const monitor = window.__monitor
    if (!monitor) return

    const snapshot = {
        errors: [...monitor.errors],
        perf: [...monitor.perf],
        ua: navigator.userAgent,
        url: location.href,
        ts: Date.now(),
        uptime: Date.now() - monitor.initTs
    }

    // ---------- 本地留存 ----------
    try {
        const raw = localStorage.getItem(STORAGE_KEY)
        const history = raw ? JSON.parse(raw) : []
        history.push(snapshot)
        // 只保留最近 20 份快照
        localStorage.setItem(STORAGE_KEY, safeStringify(history.slice(-20)))
    } catch (e) {
        // localStorage 可能被禁用
    }

    // ---------- console 占位 ----------
    if (isDev) {
        console.groupCollapsed('[monitor] report snapshot')
        console.log('endpoint:', ep || '(未配置)')
        console.log('errors:', snapshot.errors.length)
        console.log('perf:', snapshot.perf.length)
        console.log('uptime:', snapshot.uptime + 'ms')
        console.log(snapshot)
        console.groupEnd()
    }

    // ---------- 真实上报（后端接口补齐后启用）----------
    if (ep) {
        try {
            await fetch(ep, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: safeStringify(snapshot),
                // 不阻塞页面关闭
                keepalive: true
            })
            monitor.reports.push({ ts: Date.now(), ok: true, endpoint: ep })
        } catch (e) {
            monitor.reports.push({ ts: Date.now(), ok: false, error: String(e) })
        }
    }

    return snapshot
}

/** 读取本地留存的上报历史（调试用） */
export function readReportHistory() {
    try {
        const raw = localStorage.getItem(STORAGE_KEY)
        return raw ? JSON.parse(raw) : []
    } catch (e) { return [] }
}
