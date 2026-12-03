// Vite 构建工具配置文件
// @author skye17
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
    // 注册 Vue 插件：让 Vite 能识别并编译 .vue 单文件组件
    plugins: [vue()],

    // 开发服务器代理：前端代码请求 /api/xxx 时，Vite 会转发到后端 8080
    // 好处：前端只用写相对路径 /api/...，不出现跨域问题，也不用关心后端地址
    server: {
        proxy: {
            '/api': {
                target: 'http://localhost:8080',
                changeOrigin: true
            }
        }
    },

    // Vitest 单元测试配置（npm test 时使用，复用 Vite 的插件与别名）
    test: {
        environment: 'jsdom' // 模拟浏览器 DOM 环境，让组件测试可以真实挂载
    }
})
