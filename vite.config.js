// Vite 构建配置
// @author skye17
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig(async ({ mode }) => {
    const env = loadEnv(mode, process.cwd(), '')
    const mockEnabled = env.VITE_MOCK_ENABLED === 'true'

    const plugins = [vue()]

    // vite-plugin-mock：开发期本地 mock 接口，避免前后端联调依赖
    // 生产构建时自动跳过（mockEnabled 默认 false）
    if (mockEnabled) {
        try {
            const { viteMockServe } = await import('vite-plugin-mock')
            plugins.push(
                viteMockServe({
                    mockPath: 'mock',
                    enable: true,
                    logger: true
                })
            )
        } catch (e) {
            console.warn('[vite-config] vite-plugin-mock 未安装，跳过 mock 启用。运行 `npm i -D vite-plugin-mock` 即可。')
        }
    }

    return {
        plugins,

        resolve: {
            // @ 指向 src，避免到处写 ../../ 造成层级混乱
            alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
        },

        server: {
            proxy: {
                // mock 插件开启时，/api 会被插件拦截；未开启时走后端反代
                '/api': { target: 'http://localhost:8080', changeOrigin: true }
            }
        },

        build: {
            // 路由级懒加载后，把体积最大的第三方库单独拆包，首屏只下载必要代码
            rollupOptions: {
                output: {
                    manualChunks: {
                        vue: ['vue', 'vue-router', 'pinia'],
                        echarts: ['echarts']
                    }
                }
            }
        },

        test: {
            environment: 'jsdom',
            globals: true,
            // vitest 3 默认不自动解析 @ 别名到文件系统，这里显式指定
            alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
        }
    }
})
