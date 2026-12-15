<script setup>
// @author skye17
// 通用按钮：统一尺寸、变体与加载态，页面不再直接拼按钮样式
defineProps({
    variant: { type: String, default: 'primary' }, // primary / outline / ghost / danger
    size: { type: String, default: 'md' },         // md / sm
    type: { type: String, default: 'button' },
    block: Boolean,
    loading: Boolean,
    disabled: Boolean
})
</script>

<template>
  <button
    :type="type"
    class="btn"
    :class="[
      `btn--${variant}`,
      size === 'sm' ? 'btn--sm' : '',
      block ? 'btn--block' : ''
    ]"
    :disabled="disabled || loading"
  >
    <svg
      v-if="loading"
      class="w-3.5 h-3.5 animate-spin"
      viewBox="0 0 24 24"
      fill="none"
    >
      <circle
        cx="12"
        cy="12"
        r="9"
        stroke="currentColor"
        stroke-width="2.5"
        stroke-opacity=".25"
      />
      <path
        d="M21 12a9 9 0 0 0-9-9"
        stroke="currentColor"
        stroke-width="2.5"
        stroke-linecap="round"
      />
    </svg>
    <slot />
  </button>
</template>
