<script setup>
// @author skye17
// 根组件：路由出口 + 全局浮层（吐司 / 确认框）+ 登录态失效监听 + 错误边界
import { onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import ToastHost from '@/components/ui/ToastHost.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import ErrorBoundary from '@/components/errors/ErrorBoundary.vue'

const router = useRouter()
const auth = useAuthStore()
const ui = useUiStore()

// http 层检测到 401 时广播；这里统一清理登录态并回到登录页（保留来源地址）
function handleExpired() {
    if (auth.isLoggedIn) ui.warn('登录已失效，请重新登录')
    auth.clear()
    const redirect = router.currentRoute.value.fullPath
    router.replace({ name: 'login', query: redirect && redirect !== '/login' ? { redirect } : {} })
}

onMounted(() => window.addEventListener('auth:expired', handleExpired))
onUnmounted(() => window.removeEventListener('auth:expired', handleExpired))
</script>

<template>
  <ErrorBoundary>
    <RouterView />
  </ErrorBoundary>
  <ToastHost />
  <ConfirmDialog />
</template>
