<script setup>
// @author skye17
// 标签：把业务状态（已审核/待审核/预警等级）映射到统一样式
defineProps({
    type: { type: String, default: 'muted' }, // navy / ok / warn / danger / muted
    text: { type: String, required: true }
})
</script>

<template>
  <span
    class="tag"
    :class="`tag--${type}`"
  >{{ text }}</span>
</template>
