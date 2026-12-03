// 应用入口文件
// @author skye17
// 职责：创建 Vue 应用实例，加载根组件 App.vue，挂载到 index.html 中的 #app 容器
import { createApp } from 'vue'
import App from './App.vue'
import './style.css' // 引入全局样式（Tailwind 及自定义公共类）

createApp(App).mount('#app')
