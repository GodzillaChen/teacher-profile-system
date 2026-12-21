<script setup>
// @author skye17
// 页签栏：受控组件，选中项底部深蓝短线
defineProps({
    modelValue: { type: String, required: true },
    items: { type: Array, required: true } // [{ key, name }]
})
const emit = defineEmits(['update:modelValue'])
</script>

<template>
  <div class="tabs">
    <button
      v-for="item in items"
      :key="item.key"
      type="button"
      class="tab"
      :class="{ 'is-active': modelValue === item.key }"
      @click="emit('update:modelValue', item.key)"
    >
      {{ item.name }}
    </button>
  </div>
</template>
