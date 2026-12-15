<script setup>
// @author skye17
// 骨架屏：列表/卡片加载时占位，避免页面在数据回来前"闪空"
defineProps({
    rows: { type: Number, default: 5 },
    height: { type: String, default: '14px' }
})
</script>

<template>
  <div
    class="px-5 py-4"
    style="display: flex; flex-direction: column; gap: 12px"
  >
    <div
      v-for="i in rows"
      :key="i"
      class="skeleton"
      :style="{ height, width: `${100 - (i % 3) * 8}%` }"
    ></div>
  </div>
</template>
