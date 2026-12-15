// UI 组件渲染冒烟测试
import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import AppButton from '@/components/ui/AppButton.vue'
import AppModal from '@/components/ui/AppModal.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import Pagination from '@/components/ui/Pagination.vue'
import AppTabs from '@/components/ui/AppTabs.vue'

beforeEach(() => {
    const pinia = createPinia()
    setActivePinia(pinia)
})

afterEach(() => setActivePinia(null))

describe('AppButton', () => {
    it('variant=primary 渲染 .btn--primary', () => {
        const w = mount(AppButton, { props: { variant: 'primary' } })
        expect(w.classes()).toContain('btn--primary')
    })
    it('variant=outline 渲染 .btn--outline', () => {
        const w = mount(AppButton, { props: { variant: 'outline' } })
        expect(w.classes()).toContain('btn--outline')
    })
    it('variant=ghost 渲染 .btn--ghost', () => {
        const w = mount(AppButton, { props: { variant: 'ghost' } })
        expect(w.classes()).toContain('btn--ghost')
    })
    it('size=sm 渲染 .btn--sm', () => {
        const w = mount(AppButton, { props: { size: 'sm' } })
        expect(w.classes()).toContain('btn--sm')
    })
    it('默认 variant=primary，默认 size=md', () => {
        const w = mount(AppButton)
        expect(w.classes()).toContain('btn--primary')
        expect(w.classes()).not.toContain('btn--sm')
    })
})

describe('AppModal', () => {
    it('open=true 时渲染 modal 根节点', () => {
        const w = mount(AppModal, { props: { open: true, title: '标题' }, attachTo: document.body })
        // Teleport 到 body，所以要在 document 里找
        expect(document.querySelector('.modal-mask')).not.toBeNull()
        expect(document.querySelector('.modal__title').textContent).toBe('标题')
        w.unmount()
    })

    it('open=false 时不渲染 modal 根节点', () => {
        const w = mount(AppModal, { props: { open: false, title: '标题' }, attachTo: document.body })
        expect(document.querySelector('.modal-mask')).toBeNull()
        w.unmount()
    })
})

describe('EmptyState', () => {
    it('title 文案出现在 DOM', () => {
        const w = mount(EmptyState, { props: { title: '没有记录' } })
        expect(w.text()).toContain('没有记录')
    })
    it('默认 title=暂无数据', () => {
        const w = mount(EmptyState)
        expect(w.text()).toContain('暂无数据')
    })
})

describe('Pagination', () => {
    it('pages=5, currentPage=3 时渲染 5 个页码按钮', () => {
        const w = mount(Pagination, { props: { total: 50, page: 3, pages: 5, pageSize: 10 } })
        const btns = w.findAll('button.pager__btn')
        // 上一页 + 5 个页码 + 下一页 = 7 个；页码按钮不含上下翻页
        const pageBtns = btns.filter(b => ['‹', '›'].every(s => b.text() !== s))
        expect(pageBtns.length).toBe(5)
    })

    it('pages=1, page=1 时只渲染 1 个页码按钮', () => {
        const w = mount(Pagination, { props: { total: 1, page: 1, pages: 1, pageSize: 10 } })
        const pageBtns = w.findAll('button.pager__btn').filter(b => ['‹', '›'].every(s => b.text() !== s))
        expect(pageBtns.length).toBe(1)
    })
})

describe('AppTabs', () => {
    const items = [
        { key: 'basic', name: '基本信息' },
        { key: 'portrait', name: '画像' },
        { key: 'report', name: '评价报告' }
    ]

    it('items 渲染成 tab 按钮', () => {
        const w = mount(AppTabs, { props: { modelValue: 'basic', items } })
        const tabs = w.findAll('button.tab')
        expect(tabs.length).toBe(3)
        expect(tabs[0].text()).toBe('基本信息')
        expect(tabs[1].text()).toBe('画像')
        expect(tabs[2].text()).toBe('评价报告')
    })

    it('modelValue 对应的 tab 带 is-active class', () => {
        const w = mount(AppTabs, { props: { modelValue: 'portrait', items } })
        const tabs = w.findAll('button.tab')
        expect(tabs[0].classes()).not.toContain('is-active')
        expect(tabs[1].classes()).toContain('is-active')
        expect(tabs[2].classes()).not.toContain('is-active')
    })

    it('点击 tab 触发 update:modelValue', async () => {
        const w = mount(AppTabs, { props: { modelValue: 'basic', items } })
        await w.findAll('button.tab')[2].trigger('click')
        expect(w.emitted('update:modelValue')).toBeTruthy()
        expect(w.emitted('update:modelValue')[0]).toEqual(['report'])
    })
})
