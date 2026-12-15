<script setup>
// @author skye17
// 空状态：统一"没有数据"的表达，避免各页各写一句灰字
defineProps({
    title: { type: String, default: '暂无数据' },
    hint: { type: String, default: '' }
})
</script>

<template>
  <div class="empty">
    <div class="empty__mark">
      —
    </div>
    <div style="color: var(--ink-3); font-weight: 500">
      {{ title }}
    </div>
    <div
      v-if="hint"
      class="hint"
    >
      {{ hint }}
    </div>
    <slot />
  </div>
</template>
