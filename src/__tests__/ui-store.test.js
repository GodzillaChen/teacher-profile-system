// ui store 单测
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useUiStore } from '@/stores/ui'

describe('ui store', () => {
    let store
    let pinia

    beforeEach(() => {
        pinia = createPinia()
        setActivePinia(pinia)
        store = useUiStore()
        vi.useFakeTimers()
    })

    afterEach(() => {
        setActivePinia(null)
        vi.useRealTimers()
    })

    describe('toast / success / warn / error', () => {
        it('success() push 一条 success toast，队列增长且 id 递增', () => {
            const id1 = store.success('好的')
            expect(store.toasts.length).toBe(1)
            expect(store.toasts[0]).toEqual({ id: id1, message: '好的', type: 'success' })

            const id2 = store.warn('注意')
            expect(store.toasts.length).toBe(2)
            expect(id2).toBeGreaterThan(id1)
            expect(store.toasts[1]).toEqual({ id: id2, message: '注意', type: 'warn' })

            const id3 = store.error('出错')
            expect(store.toasts.length).toBe(3)
            expect(id3).toBeGreaterThan(id2)
            expect(store.toasts[2]).toEqual({ id: id3, message: '出错', type: 'error' })
        })

        it('toast() 默认 info 类型', () => {
            store.toast('hi')
            expect(store.toasts[0].type).toBe('info')
        })

        it('dismissToast(id) 移除指定 toast', () => {
            const id = store.success('x')
            store.dismissToast(id)
            expect(store.toasts).toEqual([])
        })

        it('toast 到期自动消失（fake timers）', () => {
            store.success('auto')
            expect(store.toasts.length).toBe(1)
            vi.advanceTimersByTime(2700)
            expect(store.toasts.length).toBe(0)
        })
    })

    describe('confirm / settleConfirm', () => {
        it('confirm() 打开 confirmState，settleConfirm(true) resolve 对应 boolean', async () => {
            const p = store.confirm({ title: '确定删除？', danger: true })
            expect(store.confirmState).toMatchObject({
                title: '确定删除？',
                description: '',
                confirmText: '确认',
                cancelText: '取消',
                danger: true
            })
            store.settleConfirm(true)
            await expect(p).resolves.toBe(true)
            expect(store.confirmState).toBe(null)
        })

        it('settleConfirm(false) resolve false', async () => {
            const p = store.confirm()
            store.settleConfirm(false)
            await expect(p).resolves.toBe(false)
        })

        it('重复 confirm 会把上一个 resolve 为 false，避免悬挂', async () => {
            const p1 = store.confirm({ title: 'A' })
            const p2 = store.confirm({ title: 'B' })
            await expect(p1).resolves.toBe(false)
            store.settleConfirm(true)
            await expect(p2).resolves.toBe(true)
        })
    })
})
