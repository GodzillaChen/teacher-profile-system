<script setup>
// @author skye17
// 分页条：总数 + 页码（首页/末页固定，中间折叠）
import { computed } from 'vue'

const props = defineProps({
    total: { type: Number, default: 0 },
    page: { type: Number, default: 1 },
    pages: { type: Number, default: 1 },
    pageSize: { type: Number, default: 10 }
})
const emit = defineEmits(['change'])

const lastPage = computed(() => Math.max(props.pages || 1, 1))

const items = computed(() => {
    const last = lastPage.value
    const cur = Math.min(Math.max(props.page, 1), last)
    if (last <= 7) return Array.from({ length: last }, (_, i) => ({ type: 'page', value: i + 1 }))

    const start = Math.max(2, cur - 1)
    const end = Math.min(last - 1, cur + 1)
    const list = [{ type: 'page', value: 1 }]
    if (start > 2) list.push({ type: 'gap', value: 'l' })
    for (let i = start; i <= end; i++) list.push({ type: 'page', value: i })
    if (end < last - 1) list.push({ type: 'gap', value: 'r' })
    list.push({ type: 'page', value: last })
    return list
})

function go(p) {
    const target = Math.min(Math.max(p, 1), lastPage.value)
    if (target !== props.page) emit('change', target)
}
</script>

<template>
  <div class="pager">
    <span>
      共 <strong
        class="mono"
        style="color: var(--navy)"
      >{{ total }}</strong> 条
      <span
        class="mx-1.5"
        style="color: var(--rule-strong)"
      >/</span>
      每页 {{ pageSize }} 条
    </span>
    <div class="pager__btns">
      <button
        class="pager__btn"
        :disabled="page <= 1"
        @click="go(page - 1)"
      >
        ‹
      </button>
      <template
        v-for="item in items"
        :key="item.value"
      >
        <span
          v-if="item.type === 'gap'"
          class="px-1"
          style="color: var(--ink-4)"
        >…</span>
        <button
          v-else
          class="pager__btn"
          :class="{ 'is-active': item.value === page }"
          @click="go(item.value)"
        >
          {{ item.value }}
        </button>
      </template>
      <button
        class="pager__btn"
        :disabled="page >= lastPage"
        @click="go(page + 1)"
      >
        ›
      </button>
    </div>
  </div>
</template>
