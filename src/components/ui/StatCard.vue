<script setup>
// @author skye17
// 数据卡片：看板顶部指标块，数字统一等宽，悬停轻微上浮
defineProps({
    label: { type: String, required: true },
    value: { type: [String, Number], default: '-' },
    unit: { type: String, default: '' },
    meta: { type: String, default: '' }
})
</script>

<template>
  <div class="stat rise">
    <div class="stat__label">
      {{ label }}
    </div>
    <div class="stat__value">
      {{ value }}<small v-if="unit">{{ unit }}</small>
    </div>
    <div
      v-if="meta"
      class="stat__meta"
    >
      {{ meta }}
    </div>
  </div>
</template>
