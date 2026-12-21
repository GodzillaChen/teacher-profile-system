<script setup>
// @author skye17
// 左侧导航：按角色分组，图标 + 名称；选中项沿用旧版的深蓝底白字
// 组内 item 若声明了 perm，则按当前账号的权限清单过滤（菜单不再硬编码"谁能看"）
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { navigation } from '@/config/navigation'
import { useAuthStore } from '@/stores/auth'

defineProps({ open: Boolean })
const emit = defineEmits(['close'])

const auth = useAuthStore()
const route = useRoute()
const groups = computed(() =>
    (navigation[auth.role] || [])
        .map(g => ({ ...g, items: g.items.filter(i => !i.perm || auth.can(i.perm)) }))
        .filter(g => g.items.length))

const isActive = to => route.path === to
</script>

<template>
  <!-- 窄屏遮罩 -->
  <div
    v-if="open"
    class="rail-mask"
    @click="emit('close')"
  ></div>

  <aside
    class="rail"
    :class="{ 'is-open': open }"
  >
    <div class="rail__brand">
      <div class="rail__seal">
        师
      </div>
      <div class="rail__name">
        教师数字画像
      </div>
    </div>

    <nav class="rail__body">
      <div
        v-for="group in groups"
        :key="group.label"
        class="rail__group"
      >
        <div class="rail__label">
          {{ group.label }}
        </div>
        <RouterLink
          v-for="item in group.items"
          :key="item.key"
          :to="item.to"
          class="rail__item"
          :class="{ 'is-active': isActive(item.to) }"
          @click="emit('close')"
        >
          <span class="rail__icon">{{ item.icon }}</span>
          <span class="rail__text">{{ item.name }}</span>
        </RouterLink>
      </div>
    </nav>

    <div class="rail__foot">
      <span class="rail__role">{{ auth.roleLabel }}</span>
      <span class="rail__ver">v2.0</span>
    </div>
  </aside>
</template>

<style scoped>
.rail {
    width: var(--rail-width);
    flex-shrink: 0;
    display: flex;
    flex-direction: column;
    background: var(--surface);
    border-right: 1px solid var(--rule);
    z-index: 60;
}

.rail__brand {
    display: flex;
    align-items: center;
    gap: 10px;
    height: var(--topbar-height);
    padding: 0 16px;
    border-bottom: 1px solid var(--rule);
    flex-shrink: 0;
}

.rail__seal {
    width: 30px;
    height: 30px;
    display: grid;
    place-items: center;
    background: var(--navy);
    color: #fff;
    font-size: 16px;
    font-weight: 700;
    border-radius: var(--radius);
}

.rail__name {
    font-size: 15px;
    font-weight: 700;
    color: var(--navy);
    letter-spacing: .02em;
    white-space: nowrap;
}

.rail__body {
    flex: 1;
    overflow-y: auto;
    padding: 14px 8px;
}

.rail__group + .rail__group {
    margin-top: 16px;
}

.rail__label {
    padding: 0 10px 6px;
    font-size: 11px;
    color: var(--ink-4);
}

.rail__item {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 9px 10px;
    margin-bottom: 2px;
    border-radius: var(--radius);
    color: var(--ink-2);
    font-size: 14px;
    transition: background var(--dur-fast) var(--ease-standard), color var(--dur-fast) var(--ease-standard);
}

.rail__item:hover {
    background: rgba(0, 51, 102, .05);
    color: var(--navy);
}

.rail__icon {
    width: 18px;
    font-size: 14px;
    line-height: 1;
    text-align: center;
    flex-shrink: 0;
}

.rail__text {
    flex: 1;
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.rail__item.is-active {
    background: var(--navy);
    color: #fff;
    font-weight: 500;
}

.rail__foot {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 12px 16px;
    border-top: 1px solid var(--rule);
    font-size: 11px;
    color: var(--ink-4);
    flex-shrink: 0;
}

.rail__ver {
    font-family: var(--font-mono);
}

.rail-mask {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, .35);
    z-index: 55;
}

@media (max-width: 900px) {
    .rail {
        position: fixed;
        top: 0;
        bottom: 0;
        left: 0;
        transform: translateX(-100%);
        transition: transform var(--dur) var(--ease-standard);
        box-shadow: var(--shadow-3);
    }

    .rail.is-open {
        transform: none;
    }
}
</style>
