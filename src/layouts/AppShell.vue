<script setup>
// @author skye17
// 主框架：左侧导航 + 顶栏 + 内容区
// 页面通过路由渲染，列表页用 KeepAlive 保留筛选与滚动位置（切页回来不用重新筛）
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import SideNav from '@/components/layout/SideNav.vue'
import TopBar from '@/components/layout/TopBar.vue'

const route = useRoute()
const railOpen = ref(false) // 窄屏下的抽屉状态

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
    overflow: hidden;
}

.app-shell__main {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
}

.app-shell__content {
    flex: 1;
    overflow-y: auto;
    padding: 24px;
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
</style>
