<script setup>
// @author skye17
// 通用分页条：总数统计 + 上一页 / 页码（含省略号）/ 下一页
// 页码规则：首页和末页固定显示，当前页前后各显示 2 页，其余折叠成"…"
// 例如 12 页、当前第 5 页 → 1 … 3 4 5 6 7 … 12
// 用法：<PaginationBar :total="total" :page="pageNum" :pages="pages" :page-size="10" @change="goPage" />
import { computed } from 'vue'

const props = defineProps({
    total: { type: Number, default: 0 },     // 总条数（后端 COUNT）
    page: { type: Number, default: 1 },      // 当前页码
    pages: { type: Number, default: 1 },     // 总页数
    pageSize: { type: Number, default: 10 }  // 每页条数
})
const emit = defineEmits(['change'])         // 页码变化时把目标页抛给页面

// 总页数兜底：无数据时也要显示"第 1 / 1 页"，避免出现第 1 / 0 页
const totalPages = computed(() => Math.max(props.pages || 1, 1))

// 生成页码序列：元素要么是页码，要么是省略号占位
const pageItems = computed(() => {
    const last = totalPages.value
    const cur = Math.min(Math.max(props.page, 1), last)
    const items = []

    // 页数不多时全部平铺，没有省略号的必要
    if (last <= 7) {
        for (let i = 1; i <= last; i++) items.push({ type: 'page', value: i, key: 'p' + i })
        return items
    }

    const start = Math.max(2, cur - 2)          // 中间区间的起点（避开首页）
    const end = Math.min(last - 1, cur + 2)     // 中间区间的终点（避开末页）
    items.push({ type: 'page', value: 1, key: 'p1' })
    if (start > 2) items.push({ type: 'gap', key: 'gap-left' })
    for (let i = start; i <= end; i++) items.push({ type: 'page', value: i, key: 'p' + i })
    if (end < last - 1) items.push({ type: 'gap', key: 'gap-right' })
    items.push({ type: 'page', value: last, key: 'p' + last })
    return items
})

// 点击页码：越界自动收敛，和当前页相同则不重复请求
function go(p) {
    const target = Math.min(Math.max(p, 1), totalPages.value)
    if (target !== props.page) emit('change', target)
}
</script>

<template>
    <div class="pager">
        <!-- 左侧统计信息 -->
        <div class="pager-info">
            共 <span class="pager-total">{{ total }}</span> 条记录
            <span class="pager-divider">|</span> 每页 {{ pageSize }} 条
            <span class="pager-divider">|</span> 第 {{ page }} / {{ totalPages }} 页
        </div>

        <!-- 右侧翻页控件：上一页 → 页码 → 下一页 -->
        <div class="pager-btns">
            <button class="pager-btn pager-step" :disabled="page <= 1" @click="go(page - 1)">
                ‹ 上一页
            </button>
            <span v-for="item in pageItems" :key="item.key">
                <span v-if="item.type === 'gap'" class="pager-gap">…</span>
                <button v-else class="pager-btn pager-num" :class="{ 'is-active': item.value === page }"
                    @click="go(item.value)">
                    {{ item.value }}
                </button>
            </span>
            <button class="pager-btn pager-step" :disabled="page >= totalPages" @click="go(page + 1)">
                下一页 ›
            </button>
        </div>
    </div>
</template>

<style scoped>
/* 分页条容器：与表格留出分隔线，窄屏自动换行 */
.pager {
    @apply flex flex-wrap justify-between items-center gap-3 mt-4 pt-4 border-t border-border-light;
}
.pager-info {
    @apply text-sm text-gray-500;
}
.pager-total {
    @apply font-medium text-primary;
}
.pager-divider {
    @apply text-border-light mx-1;
}
.pager-btns {
    @apply flex flex-wrap items-center gap-1;
}
/* 翻页按钮：悬停上浮 + 主色描边，禁用时降透明度 */
.pager-btn {
    @apply px-3 py-1.5 rounded-md text-sm leading-none border border-border-light bg-white text-gray-600
           transition-all duration-200 select-none;
}
.pager-btn:hover:not(:disabled) {
    @apply border-primary text-primary -translate-y-0.5 shadow-sm;
}
.pager-btn:active:not(:disabled) {
    @apply translate-y-0 scale-95;
}
.pager-btn:disabled {
    @apply opacity-40 cursor-not-allowed;
}
/* 数字页码：固定宽度，避免位数变化时按钮左右跳动 */
.pager-num {
    @apply w-9 px-0 text-center;
}
/* 当前页：主色实底，并播放一次轻微弹入动画 */
.is-active {
    @apply bg-primary border-primary text-white shadow-sm;
    animation: pager-pop .24s ease-out;
}
.pager-gap {
    @apply px-1 text-gray-400 select-none;
}
@keyframes pager-pop {
    from { transform: scale(.86); }
    to   { transform: scale(1); }
}
</style>
