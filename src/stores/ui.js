// @author skye17
// 全局交互状态：轻提示（toast）与确认对话框（confirm）
// 目标：彻底替代散落在各页面的原生 alert / confirm / prompt
import { defineStore } from 'pinia'

// 确认框的 resolve 放在模块作用域，避免把函数存进响应式 state
let confirmResolve = null
let seq = 0

export const useUiStore = defineStore('ui', {
    state: () => ({
        toasts: [],
        confirmState: null
    }),

    actions: {
        /**
         * 轻提示：自动消失，不打断操作
         * @param {string} message 文案
         * @param {'info'|'success'|'warn'|'error'} type 类型
         * @param {number} duration 停留毫秒
         */
        toast(message, type = 'info', duration = 2600) {
            const id = ++seq
            this.toasts.push({ id, message, type })
            window.setTimeout(() => this.dismissToast(id), duration)
            return id
        },

        success(message) {
            return this.toast(message, 'success')
        },

        warn(message) {
            return this.toast(message, 'warn', 3200)
        },

        error(message) {
            return this.toast(message, 'error', 3600)
        },

        dismissToast(id) {
            const i = this.toasts.findIndex(t => t.id === id)
            if (i > -1) this.toasts.splice(i, 1)
        },

        /**
         * 确认对话框：返回 Promise<boolean>，用于删除、审核、停用等有后果的操作
         * @param {{title:string, description?:string, confirmText?:string, cancelText?:string, danger?:boolean}} options
         */
        confirm(options = {}) {
            // 已有确认框时先按取消收尾，避免 promise 悬挂
            if (confirmResolve) this.settleConfirm(false)
            return new Promise(resolve => {
                confirmResolve = resolve
                this.confirmState = {
                    title: options.title || '请确认',
                    description: options.description || '',
                    confirmText: options.confirmText || '确认',
                    cancelText: options.cancelText || '取消',
                    danger: Boolean(options.danger)
                }
            })
        },

        settleConfirm(ok) {
            this.confirmState = null
            if (confirmResolve) {
                confirmResolve(ok)
                confirmResolve = null
            }
        }
    }
})
