<script setup>
// @author skye17
// 页面标题区：标题 + 说明 + 右侧操作
defineProps({
    title: { type: String, required: true },
    sub: { type: String, default: '' }
})
</script>

<template>
  <header class="page-head">
    <div>
      <h1 class="page-head__title">
        {{ title }}
      </h1>
      <p
        v-if="sub"
        class="page-head__sub"
      >
        {{ sub }}
      </p>
    </div>
    <div
      v-if="$slots.actions"
      class="page-head__actions"
    >
      <slot name="actions" />
    </div>
  </header>
</template>
