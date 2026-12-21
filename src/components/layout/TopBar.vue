<script setup>
// @author skye17
// 顶栏：面包屑 + 设置入口（校级）+ 用户菜单
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { adminSettings } from '@/config/navigation'
import ChangePwdModal from '@/components/domain/ChangePwdModal.vue'
import AppIcon from '@/components/ui/AppIcon.vue'

const emit = defineEmits(['toggle-rail'])

const auth = useAuthStore()
const ui = useUiStore()
const router = useRouter()
const route = useRoute()

const settingsOpen = ref(false)
const userOpen = ref(false)
const pwdOpen = ref(false)
const barRef = ref(null)

const crumb = computed(() => ({ group: route.meta.group || '', title: route.meta.title || '' }))
const settingsActive = computed(() => adminSettings.some(item => item.to === route.path))
const initial = computed(() => (auth.displayName || '·').slice(0, 1))

function closeAll() {
    settingsOpen.value = false
    userOpen.value = false
}

function onDocClick(e) {
    if (barRef.value && !barRef.value.contains(e.target)) closeAll()
}

function onKey(e) {
    if (e.key === 'Escape') closeAll()
}

// 路由跳转后收起浮层，避免菜单停留在上一个页面
watch(() => route.path, closeAll)

onMounted(() => {
    document.addEventListener('click', onDocClick)
    document.addEventListener('keydown', onKey)
})
onUnmounted(() => {
    document.removeEventListener('click', onDocClick)
    document.removeEventListener('keydown', onKey)
})

async function handleLogout() {
    userOpen.value = false
    const ok = await ui.confirm({
        title: '退出登录',
        description: '退出后需要重新输入工号与密码才能进入系统。',
        confirmText: '退出登录'
    })
    if (!ok) return
    await auth.logout()
    router.replace({ name: 'login' })
}

function openPwd() {
    userOpen.value = false
    pwdOpen.value = true
}
</script>

<template>
  <header
    ref="barRef"
    class="topbar"
  >
    <div class="topbar__left">
      <button
        class="btn-icon topbar__burger"
        aria-label="展开导航"
        @click="emit('toggle-rail')"
      >
        <svg
          class="w-4 h-4"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
          stroke-linecap="round"
        >
          <path d="M4 7h16M4 12h16M4 17h16" />
        </svg>
      </button>
      <span class="topbar__brand">青年教师数字画像评价系统</span>
      <span class="topbar__sep"></span>
      <div class="topbar__crumb">
        <span class="topbar__group">{{ crumb.group }}</span>
        <span class="topbar__slash">/</span>
        <span class="topbar__title">{{ crumb.title }}</span>
      </div>
    </div>

    <div class="topbar__right">
      <!-- 设置：校级管理员的低频全局页面收纳在此 -->
      <div
        v-if="auth.isAdmin"
        class="relative"
      >
        <button
          class="topbar__btn"
          :class="{ 'is-active': settingsActive || settingsOpen }"
          @click="settingsOpen = !settingsOpen; userOpen = false"
        >
          <svg
            class="w-4 h-4"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <circle
              cx="12"
              cy="12"
              r="3.1"
            />
            <path
              d="M19.4 15a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.7 1.7 0 0 0-1.87-.34 1.7 1.7 0 0 0-1.03 1.56V21a2 2 0 1 1-4 0v-.11a1.7 1.7 0 0 0-1.11-1.56 1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.6 15a1.7 1.7 0 0 0-1.56-1.03H3a2 2 0 1 1 0-4h.11A1.7 1.7 0 0 0 4.67 8.9a1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.7 1.7 0 0 0 1.87.34H9a1.7 1.7 0 0 0 1-1.56V3a2 2 0 1 1 4 0v.11a1.7 1.7 0 0 0 1.03 1.56 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.7 1.7 0 0 0-.34 1.87V9a1.7 1.7 0 0 0 1.56 1H21a2 2 0 1 1 0 4h-.11a1.7 1.7 0 0 0-1.49 1z"
            />
          </svg>
          <span>设置</span>
        </button>

        <Transition name="route-fade">
          <div
            v-if="settingsOpen"
            class="popover"
            style="width: 268px"
          >
            <div class="popover__label">
              系统设置
            </div>
            <RouterLink
              v-for="item in adminSettings"
              :key="item.key"
              :to="item.to"
              class="popover__item"
              :class="{ 'is-active': route.path === item.to }"
              @click="settingsOpen = false"
            >
              <span class="popover__icon">
                <AppIcon
                  :name="item.icon"
                  :size="16"
                />
              </span>
              <span class="popover__text">
                <span class="popover__name">{{ item.name }}</span>
                <span class="popover__desc">{{ item.desc }}</span>
              </span>
            </RouterLink>
            <div class="popover__foot">
              仅校级管理者可见
            </div>
          </div>
        </Transition>
      </div>

      <span class="topbar__divider"></span>

      <!-- 用户菜单 -->
      <div class="relative">
        <button
          class="topbar__user"
          @click="userOpen = !userOpen; settingsOpen = false"
        >
          <span class="topbar__avatar">{{ initial }}</span>
          <span class="topbar__who">
            <span class="topbar__name">{{ auth.displayName }}</span>
            <span class="topbar__role">{{ auth.roleLabel }}</span>
          </span>
          <svg
            class="w-3 h-3"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path d="M6 9l6 6 6-6" />
          </svg>
        </button>

        <Transition name="route-fade">
          <div
            v-if="userOpen"
            class="popover"
            style="width: 200px"
          >
            <button
              class="popover__item"
              @click="openPwd"
            >
              <span class="popover__name">修改密码</span>
            </button>
            <button
              class="popover__item"
              @click="handleLogout"
            >
              <span
                class="popover__name"
                style="color: var(--danger)"
              >退出登录</span>
            </button>
          </div>
        </Transition>
      </div>
    </div>

    <ChangePwdModal v-model:open="pwdOpen" />
  </header>
</template>

<style scoped>
.topbar {
    position: relative;
    z-index: 50;
    height: var(--topbar-height);
    flex-shrink: 0;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    padding: 0 20px;
    background: var(--surface);
    border-bottom: 1px solid var(--rule);
}

.topbar__left {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
}

.topbar__brand {
    font-size: calc(var(--text-h1) - 1px);
    font-weight: 700;
    color: var(--navy);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.topbar__sep {
    width: 1px;
    height: 18px;
    background: var(--rule);
    margin: 0 4px;
}

.topbar__burger {
    display: none;
}

.topbar__crumb {
    display: flex;
    align-items: baseline;
    gap: 8px;
    min-width: 0;
    font-size: var(--text-sm);
}

.topbar__group {
    font-size: var(--text-xs);
    color: var(--ink-4);
    letter-spacing: .06em;
    white-space: nowrap;
}

.topbar__slash {
    color: var(--rule-strong);
}

.topbar__title {
    color: var(--ink);
    font-weight: 600;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.topbar__right {
    display: flex;
    align-items: center;
    gap: 8px;
}

.topbar__btn {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    height: 34px;
    padding: 0 12px;
    border: 1px solid var(--rule);
    border-radius: var(--radius);
    background: transparent;
    color: var(--ink-2);
    font-size: var(--text-sm);
    transition: background var(--dur-fast) var(--ease-standard),
        color var(--dur-fast) var(--ease-standard),
        border-color var(--dur-fast) var(--ease-standard);
}

.topbar__btn:hover {
    border-color: var(--navy);
    color: var(--navy);
    background: var(--navy-soft);
}

.topbar__btn.is-active {
    border-color: rgba(0, 51, 102, .35);
    color: var(--navy);
    background: var(--navy-soft);
}

.topbar__divider {
    width: 1px;
    height: 20px;
    background: var(--rule);
    margin: 0 2px;
}

.topbar__user {
    display: flex;
    align-items: center;
    gap: 8px;
    height: 38px;
    padding: 0 8px;
    border: 1px solid transparent;
    border-radius: var(--radius);
    background: transparent;
    transition: background var(--dur-fast) var(--ease-standard),
        border-color var(--dur-fast) var(--ease-standard);
}

.topbar__user:hover {
    border-color: var(--rule);
    background: var(--surface-tint);
}

.topbar__avatar {
    width: 26px;
    height: 26px;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: var(--navy-soft);
    color: var(--navy);
    font-size: 12px;
    font-weight: 600;
}

.topbar__who {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    line-height: 1.15;
}

.topbar__name {
    max-width: 9em;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: var(--text-sm);
    color: var(--ink);
}

.topbar__role {
    font-size: 10px;
    color: var(--ink-4);
 
    letter-spacing: .04em;
}

/* 下拉浮层：所有顶栏菜单共用 */
.popover {
    position: absolute;
    right: 0;
    top: calc(100% + 8px);
    max-width: calc(100vw - 24px);
    padding: 6px;
    background: var(--surface);
    border: 1px solid var(--rule-soft);
    border-radius: var(--radius-lg);
    box-shadow: var(--shadow-3);
}

.popover__label {
    padding: 6px 10px 8px;
    font-size: 10px;
    letter-spacing: .18em;
    color: var(--ink-4);
    text-transform: uppercase;
}

.popover__item {
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;
    padding: 8px 10px;
    border: 0;
    border-radius: var(--radius);
    background: transparent;
    text-align: left;
    transition: background var(--dur-fast) var(--ease-standard);
}

.popover__icon {
    width: 26px;
    height: 26px;
    display: grid;
    place-items: center;
    flex-shrink: 0;
    border-radius: var(--radius);
    background: var(--surface-tint);
    font-size: 13px;
}

.popover__text {
    display: flex;
    flex-direction: column;
    min-width: 0;
}

.popover__item:hover,
.popover__item.is-active {
    background: var(--navy-soft);
}

.popover__name {
    font-size: var(--text-sm);
    color: var(--ink);
}

.popover__item.is-active .popover__name {
    color: var(--navy);
    font-weight: 600;
}

.popover__desc {
    margin-top: 1px;
    font-size: var(--text-micro);
    color: var(--ink-4);
}

.popover__foot {
    margin-top: 4px;
    padding: 8px 10px 4px;
    border-top: 1px solid var(--rule-soft);
    font-size: var(--text-micro);
    color: var(--ink-4);
}

/* 中等宽度：面包屑只保留当前页标题，顶栏不换行 */
@media (max-width: 1180px) {

    .topbar__group,
    .topbar__slash {
        display: none;
    }
}

@media (max-width: 1024px) {
    .topbar__brand,
    .topbar__sep {
        display: none;
    }
}

@media (max-width: 900px) {
    .topbar {
        padding: 0 14px;
    }

    .topbar__burger {
        display: inline-flex;
    }
}

@media (max-width: 720px) {
    .topbar {
        gap: 8px;
        padding: 0 10px;
    }

    .topbar__crumb {
        font-size: var(--text-xs);
    }

    .topbar__who {
        display: none;
    }

    .topbar__btn span {
        display: none;
    }

    .topbar__btn {
        width: 34px;
        justify-content: center;
        padding: 0;
    }

    .topbar__divider {
        display: none;
    }
}
</style>
