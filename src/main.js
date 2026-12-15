// 应用入口
// @author skye17
// 职责：装配 Pinia 状态、路由与全局样式，挂载根组件
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'

import './styles/tokens.css'
import './styles/base.css'
import { initMonitor } from '@/utils/monitor'

const app = createApp(App)

// 全局兜底：捕获未被 ErrorBoundary 吸收的异常，打完整堆栈；
// initMonitor 会包装此 handler，将错误统一收集到 window.__monitor.errors
app.config.errorHandler = (err, instance, info) => {
    console.error('[Vue errorHandler]', info, err)
}

app.use(createPinia())
app.use(router)

// 错误 / 性能监控：必须在 app.config 和 router 就绪后、mount 前调用
initMonitor({ app, router })

app.mount('#app')
