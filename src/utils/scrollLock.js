// @author skye17
// 页面滚动锁：支持多个浮层叠加，只有最后一个关闭时才恢复滚动
let lockCount = 0

export function lockScroll() {
    lockCount += 1
    if (lockCount === 1) document.body.style.overflow = 'hidden'
}

export function unlockScroll() {
    lockCount = Math.max(0, lockCount - 1)
    if (lockCount === 0) document.body.style.overflow = ''
}
