<script setup>
// @author skye17
// 弹窗外壳：负责遮罩、聚焦、Esc 关闭与滚动锁定，内容由页面提供
import { onUnmounted, watch } from 'vue'
import { lockScroll, unlockScroll } from '@/utils/scrollLock'

const props = defineProps({
    open: Boolean,
    title: { type: String, required: true },
    sub: { type: String, default: '' },
    width: { type: String, default: '560px' },
    closeOnMask: { type: Boolean, default: true }
})
const emit = defineEmits(['update:open'])

function close() {
    emit('update:open', false)
}

function onKey(e) {
    if (e.key === 'Escape') close()
}

let scrollLocked = false

function bind(active) {
    if (active) {
        document.addEventListener('keydown', onKey)
        if (!scrollLocked) {
            scrollLocked = true
            lockScroll()
        }
    } else {
        document.removeEventListener('keydown', onKey)
        if (scrollLocked) {
            scrollLocked = false
            unlockScroll()
        }
    }
}

watch(() => props.open, bind, { immediate: true })
onUnmounted(() => bind(false))
</script>

<template>
  <Teleport to="body">
    <Transition name="route-fade">
      <div
        v-if="open"
        class="modal-mask"
        @click.self="closeOnMask && close()"
      >
        <div
          class="modal"
          :style="{ maxWidth: width }"
          role="dialog"
          aria-modal="true"
        >
          <div class="modal__head">
            <div>
              <div class="modal__title">
                {{ title }}
              </div>
              <div
                v-if="sub"
                class="modal__sub"
              >
                {{ sub }}
              </div>
            </div>
            <button
              class="btn-icon"
              aria-label="关闭"
              @click="close"
            >
              <svg
                class="w-4 h-4"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.8"
                stroke-linecap="round"
              >
                <path d="M6 6l12 12M18 6L6 18" />
              </svg>
            </button>
          </div>
          <div class="modal__body">
            <slot />
          </div>
          <div
            v-if="$slots.footer"
            class="modal__foot"
          >
            <slot name="footer" />
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>
