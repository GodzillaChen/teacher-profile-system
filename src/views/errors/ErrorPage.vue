<script setup>
// @author skye17
// 纯展示型错误页：按 query.code 决定文案，不处理异常本身
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

defineOptions({ name: 'ErrorPage' })

const route = useRoute()
const router = useRouter()

const code = computed(() => String(route.query.code || '500'))

const preset = computed(() => {
    switch (code.value) {
        case '401':
            return { title: '未授权', desc: '登录已失效或账号无权限，请重新登录后再试。' }
        case '403':
            return { title: '禁止访问', desc: '该页面仅对特定角色开放，你当前账号暂无权限。' }
        case '404':
            return { title: '页面不存在', desc: '你访问的地址可能已被移除或拼写有误。' }
        case '500':
        default:
            return { title: '服务器开小差了', desc: '请求遇到了未预期的异常，请稍后重试。' }
    }
})

function goHome() {
    router.replace('/')
}

function retry() {
    location.reload()
}
</script>

<template>
  <div class="page-root">
    <section
      class="card"
      style="margin: 40px auto; max-width: 520px"
    >
      <div class="empty">
        <div
          class="empty__mark mono"
          style="font-size: 18px"
        >
          {{ code }}
        </div>
        <div
          class="sec-head"
          style="margin-bottom: 6px; border-left: 2px solid var(--danger)"
        >
          <span class="sec-head__text">{{ preset.title }}</span>
        </div>
        <p
          class="hint"
          style="max-width: 380px; line-height: 1.8"
        >
          {{ preset.desc }}
        </p>
        <div class="flex gap-2 mt-3">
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
        </div>
      </div>
    </section>
  </div>
</template>
