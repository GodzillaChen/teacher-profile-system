// 页面切换过渡（Transition）回归测试
// @author skye17
//
// 背景：本项目各页面视图（src/views/*.vue）的模板大多是"多根节点"结构，
// 例如 AdminTeacher.vue 的模板里有两个平级的 <div> 根。
// 而 Vue 的 <Transition> 要求子组件是"单根"的：
//   - 修复前：<Transition> 直接包裹 <component :is>（多根组件）→ 真实浏览器中切换菜单后白屏
//   - 修复后：<Transition> 内用一层带 :key 的 div 包裹（单根）→ 动画正常、内容正常渲染
//     （修复位置见 MainLayout.vue 内容区的注释）
//
// 测试可行性说明：jsdom 中 Vue 会静默跳过过渡时序（读不到真实 CSS 时长、无真实 CSSOM），
// 白屏无法在 jsdom 里复现，Vue 也不会发警告。因此本套件从两个层面守护：
//   1. 行为层：单根包裹 div 的写法在 out-in 模式下能正常完成"旧页卸载 → 新页渲染"
//   2. 结构层：直接检查 MainLayout.vue 源码，防止包裹层被误删回退成 bug 写法

import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { defineComponent, h, ref, Transition, nextTick } from 'vue'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import { store } from '../store.js'
import MainLayout from '../components/MainLayout.vue'

// jsdom 无法初始化 echarts（没有 canvas），把图表组件替换成空壳 div，
// 让测试聚焦在"页面切换渲染"这件事上，也避免无关报错
vi.mock('../components/VChart.vue', () => ({
    default: defineComponent({ name: 'VChart', render: () => h('div', { class: 'vchart-stub' }) })
}))

// out-in 过渡在 jsdom 中没有真实动画（不渲染 CSS），但"旧页离开 → 新页进入"的时序仍在，
// 给一点真实时间等过渡跑完再断言
const wait = (ms = 500) => new Promise((r) => setTimeout(r, ms))

// 模拟"多根节点"页面：render 返回数组 = 两个平级根节点（与 views 下页面结构一致）
// 注意用 render 函数而不是 template 字符串，因为 Vite 安装的 Vue 是运行时版本（不含模板编译器）
const PageA = defineComponent({
    render: () => [h('div', { class: 'page-header' }, '页面A标题'), h('div', { class: 'card' }, '页面A内容')]
})
const PageB = defineComponent({
    render: () => [h('div', { class: 'page-header' }, '页面B标题'), h('div', { class: 'card' }, '页面B内容')]
})

// ---------- 修复后的写法（MainLayout 当前实现） ----------
// Transition 内用带 key 的单根 div 包裹多根组件
const FixedLayout = defineComponent({
    setup() {
        const page = ref('a')
        return { page }
    },
    render() {
        const pages = { a: PageA, b: PageB }
        return h('div', [
            h('button', { class: 'switch', onClick: () => (this.page = 'b') }, '切换到B'),
            h(Transition, { name: 'page', mode: 'out-in' }, {
                default: () => h('div', { key: this.page }, [h(pages[this.page])])
            })
        ])
    }
})

describe('Transition 包裹多根节点页面（过渡 bug 回归）', () => {
    it('修复写法行为验证：单根包裹 div 下，out-in 切换正常完成（旧页卸载、新页渲染）', async () => {
        const wrapper = mount(FixedLayout)
        expect(wrapper.text()).toContain('页面A内容')

        await wrapper.find('button.switch').trigger('click')
        await nextTick()
        await wait()

        expect(wrapper.text()).toContain('页面B内容')     // 新页已进入
        expect(wrapper.text()).not.toContain('页面A内容') // out-in：旧页已卸载
        wrapper.unmount()
    })

    it('结构守卫：MainLayout 的 Transition 内必须保留带 :key 的单根包裹 div', () => {
        // jsdom 复现不了浏览器里的白屏，所以直接守护修复模式本身：
        // Transition 与动态组件之间必须有一层 <div :key="store.currentMenu"> 包裹
        // （npm test 的工作目录是项目根目录，用 cwd 拼路径；jsdom 环境下 import.meta.url 不是 file 协议）
        const src = readFileSync(resolve(process.cwd(), 'src/components/MainLayout.vue'), 'utf-8')
        const hasWrapper = /<Transition[^>]*>[\s\S]*?<div\s+:key="store\.currentMenu">[\s\S]*?<component\s+:is=/.test(src)
        expect(hasWrapper).toBe(true)
    })
})

describe('MainLayout 页面切换集成测试', () => {
    beforeEach(() => {
        // store 是全局单例，每个用例前重置登录态与弹窗状态
        store.currentUser = { id: 'admin', name: '李主任', role: 'admin' }
        store.currentMenu = 'adminTeacher' // 先定位到"个体画像抽查"页（多根节点视图之一）
        store.showPwdModal = false
        store.showImportModal = false
        store.showAddUserModal = false
        store.teacherInfoModalType = ''
    })

    it('登录后渲染顶栏、侧边栏菜单和当前页面', () => {
        const wrapper = mount(MainLayout)
        expect(wrapper.text()).toContain('青年教师数字画像评价系统')
        expect(wrapper.text()).toContain('个体画像抽查')
        expect(wrapper.findAll('.nav-item').length).toBeGreaterThan(0)
        wrapper.unmount()
    })

    it('切换菜单：旧页卸载、新页渲染（核心回归点）', async () => {
        const wrapper = mount(MainLayout)
        expect(wrapper.text()).toContain('全校教师画像检索') // AdminTeacher 页面独有文案

        store.currentMenu = 'adminWarning' // 切到"全校预警总览"页
        await nextTick()
        await wait()

        expect(wrapper.text()).toContain('全校预警总览')     // 新页出现
        // 注意不能用菜单名"个体画像抽查"判断旧页是否卸载——它同时出现在侧边栏里；
        // 要用页面内容里独有的文案
        expect(wrapper.text()).not.toContain('全校教师画像检索') // 旧页已卸载
        wrapper.unmount()
    })
})
