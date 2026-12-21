<script setup>
// @author skye17
// 确认对话框：Promise 化调用（ui.confirm(...)），替代原生 confirm
import { computed, onMounted, onUnmounted, watch } from 'vue'
import { useUiStore } from '@/stores/ui'
import { lockScroll, unlockScroll } from '@/utils/scrollLock'

const ui = useUiStore()
const state = computed(() => ui.confirmState)

// 确认框同样锁滚动；与 AppModal 叠加时由引用计数统一恢复
let scrollLocked = false
watch(state, value => {
    if (value && !scrollLocked) {
        scrollLocked = true
        lockScroll()
    } else if (!value && scrollLocked) {
        scrollLocked = false
        unlockScroll()
    }
})

function onKey(e) {
    if (!state.value) return
    if (e.key === 'Escape') ui.settleConfirm(false)
    if (e.key === 'Enter') ui.settleConfirm(true)
}

onMounted(() => window.addEventListener('keydown', onKey))
onUnmounted(() => window.removeEventListener('keydown', onKey))
</script>

<template>
  <Teleport to="body">
    <Transition name="route-fade">
      <div
        v-if="state"
        class="modal-mask"
        @click.self="ui.settleConfirm(false)"
      >
        <div
          class="modal"
          style="max-width: 420px"
          role="alertdialog"
          aria-modal="true"
        >
          <div class="modal__head">
            <div class="modal__title">
              {{ state.title }}
            </div>
          </div>
          <div class="modal__body">
            <p
              v-if="state.description"
              style="color: var(--ink-2); font-size: var(--text-sm)"
            >
              {{ state.description }}
            </p>
            <slot />
          </div>
          <div class="modal__foot">
            <button
              class="btn btn--ghost"
              @click="ui.settleConfirm(false)"
            >
              {{ state.cancelText }}
            </button>
            <button
              class="btn"
              :class="state.danger ? 'btn--danger' : 'btn--primary'"
              @click="ui.settleConfirm(true)"
            >
              {{ state.confirmText }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>
