<script setup>
// @author skye17
// 主框架：左侧导航 + 顶栏 + 内容区
// 页面通过路由渲染，列表页用 KeepAlive 保留筛选与滚动位置（切页回来不用重新筛）
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SideNav from '@/components/layout/SideNav.vue'
import TopBar from '@/components/layout/TopBar.vue'
import { lockScroll, unlockScroll } from '@/utils/scrollLock'

const route = useRoute()
const railOpen = ref(false) // 窄屏下的抽屉状态

// 抽屉只在窄屏生效：拉宽窗口后自动收起，避免遮罩留在页面上挡住内容
const desktopQuery = typeof window.matchMedia === 'function'
    ? window.matchMedia('(min-width: 901px)')
    : null
function onViewportChange(e) {
    if (e.matches) railOpen.value = false
}
onMounted(() => desktopQuery?.addEventListener('change', onViewportChange))
onUnmounted(() => desktopQuery?.removeEventListener('change', onViewportChange))

// 路由变化时收起抽屉（例如浏览器前进/后退）
watch(() => route.path, () => {
    railOpen.value = false
})

// 抽屉打开时锁住背景滚动，关闭后恢复（与弹窗共用引用计数）
let drawerLocked = false
watch(railOpen, open => {
    if (open && !drawerLocked) {
        drawerLocked = true
        lockScroll()
    } else if (!open && drawerLocked) {
        drawerLocked = false
        unlockScroll()
    }
})

// 需要保留状态的列表页：路由 name 与组件名一致
const KEEP_ALIVE = [
    'teacher-research', 'dept-teachers', 'dept-warnings', 'admin-teachers',
    'admin-warnings', 'admin-logs', 'dept-directory'
]
const keepInclude = computed(() => KEEP_ALIVE)
</script>

<template>
  <div class="app-shell">
    <SideNav
      :open="railOpen"
      @close="railOpen = false"
    />

    <div class="app-shell__main">
      <TopBar @toggle-rail="railOpen = !railOpen" />

      <main class="app-shell__content">
        <div class="app-shell__inner">
          <RouterView v-slot="{ Component }">
            <Transition
              name="route-fade"
              mode="out-in"
            >
              <KeepAlive :include="keepInclude">
                <component
                  :is="Component"
                  :key="route.name"
                />
              </KeepAlive>
            </Transition>
          </RouterView>
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
    display: flex;
    height: 100vh;
    height: 100dvh;
    overflow: hidden;
}

.app-shell__main {
    flex: 1;
    min-width: 0;
    min-height: 0;
    display: flex;
    flex-direction: column;
}

.app-shell__content {
    flex: 1;
    min-height: 0;
    overflow-y: auto;
    /* 固定滚动条槽位，切换长短页面时内容不会左右跳 */
    scrollbar-gutter: stable;
    overscroll-behavior: contain;
    padding: var(--page-pad);
}

.app-shell__inner {
    max-width: var(--content-max);
    margin: 0 auto;
}

@media (max-width: 900px) {
    .app-shell__content {
        padding: 20px 16px 40px;
    }
}

@media (max-width: 720px) {
    .app-shell__content {
        padding: 16px 12px 32px;
    }
}
</style>
