<script setup>
// @author skye17
// 错误边界：捕获子组件渲染异常，显示 fallback 兜底
// 路由切换时自动重置，避免上一个页面的错误污染新页面
import { onErrorCaptured, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

defineOptions({ name: 'ErrorBoundary' })

const props = defineProps({
    name: { type: String, default: '' }
})

const route = useRoute()
const router = useRouter()

const hasError = ref(false)
const error = ref(null)

function reset() {
    hasError.value = false
    error.value = null
}

onErrorCaptured((err, instance, info) => {
    // 堆栈打到控制台，方便开发定位；向监控中心上报的逻辑留 P2
    console.error('[ErrorBoundary]', props.name || instance?.type?.name || '(anonymous)', info, err)
    error.value = err
    hasError.value = true
    // 返回 false 阻止异常继续向上传播，由当前边界兜底
    return false
})

// 路由跳走时重置，让新页面正常渲染
watch(() => route.path, () => reset())

function goHome() {
    reset()
    router.replace('/')
}

function retry() {
    reset()
}
</script>

<template>
  <slot v-if="!hasError" />
  <div
    v-else
    class="card"
    style="margin: 40px auto; max-width: 520px"
  >
    <div class="empty">
      <div class="empty__mark">
        !
      </div>
      <div
        class="sec-head"
        style="margin-bottom: 8px; border-left: 2px solid var(--danger)"
      >
        <span class="sec-head__text">页面出了点问题</span>
      </div>
      <p
        class="hint"
        style="max-width: 380px; line-height: 1.8"
      >
        {{ error?.message || '组件渲染时抛出了未处理的异常。' }}
      </p>
      <div class="flex gap-2 mt-2">
        <slot
          name="fallback"
          :error="error"
          :reset="reset"
        >
          <button
            class="btn btn--outline"
            @click="goHome"
          >
            返回首页
          </button>
          <button
            class="btn btn--primary"
            @click="retry"
          >
            重试
          </button>
        </slot>
      </div>
    </div>
  </div>
</template>
