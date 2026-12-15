// @author skye17
// ECharts 懒加载包装
// echarts 完整体积约 1MB+（gzip 后仍 300KB），不打进首屏主包；
// 只在第一个页面真正需要图表时才动态 import，并行被后续页面复用同一个 Promise
let echartsPromise = null

/**
 * 按需加载 echarts，返回带 init/graphic 的库对象。
 * 注意：echarts 的 ESM 入口（package.json 的 module 字段）只有命名导出，没有 default，
 * 生产构建里 m.default 是 undefined；开发模式预打包又可能带 default。两种形态都要兼容。
 * @returns {Promise<typeof import('echarts')>}
 */
export function loadECharts() {
    if (!echartsPromise) {
        echartsPromise = import(/* webpackChunkName: "echarts" */ 'echarts').then(m => {
            const lib = m.default && typeof m.default.init === 'function' ? m.default : m
            if (typeof lib.init !== 'function') {
                // 让错误信息可读，避免只看到 "reading 'init' of undefined"
                throw new Error('ECharts 加载失败：模块中没有 init 方法')
            }
            return lib
        })
    }
    return echartsPromise
}
