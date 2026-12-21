<script setup>
// @author skye17
// 轻提示容器：右上角？不，居中顶部，自动消失，不阻塞操作
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()

const styles = {
    info: 'border-left: 3px solid var(--navy)',
    success: 'border-left: 3px solid var(--ok)',
    warn: 'border-left: 3px solid var(--warn)',
    error: 'border-left: 3px solid var(--danger)'
}
</script>

<template>
  <div class="toast-host">
    <TransitionGroup name="toast">
      <div
        v-for="t in ui.toasts"
        :key="t.id"
        class="toast"
        :style="styles[t.type]"
      >
        <span
          class="toast__mark"
          :class="`is-${t.type}`"
        ></span>
        <span>{{ t.message }}</span>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 240px;
    max-width: min(520px, calc(100vw - 24px));
    padding: 11px 16px;
    background: var(--surface);
    border: 1px solid var(--rule-soft);
    border-radius: var(--radius);
    box-shadow: var(--shadow-2);
    font-size: var(--text-sm);
    color: var(--ink);
}

.toast__mark {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    flex-shrink: 0;
    background: var(--navy);
}

.toast__mark.is-success {
    background: var(--ok);
}

.toast__mark.is-warn {
    background: var(--warn);
}

.toast__mark.is-error {
    background: var(--danger);
}

.toast-enter-active {
    transition: opacity var(--dur-slow) var(--ease-enter),
        transform var(--dur-slow) var(--ease-enter);
}

.toast-leave-active {
    transition: opacity var(--dur-fast) var(--ease-leave),
        transform var(--dur-fast) var(--ease-leave);
}

.toast-enter-from,
.toast-leave-to {
    opacity: 0;
    transform: translateY(-8px);
}
</style>
