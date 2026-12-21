<script setup>
// @author skye17
// 统一图标：24 栅格线性 SVG，跟随 currentColor 与字号
// 用 SVG 替换原先的 emoji，避免不同系统 / 分辨率下图标字形和大小不一致
import { computed } from 'vue'

const props = defineProps({
    name: { type: String, required: true },
    size: { type: [Number, String], default: 18 },
    strokeWidth: { type: [Number, String], default: 1.7 }
})

// 每个图标由基础图形组成，统一描边、无填充
const ICONS = {
    // 看板 / 总览
    dashboard: [
        { r: [3.5, 3.5, 7, 7, 1.5] },
        { r: [13.5, 3.5, 7, 7, 1.5] },
        { r: [3.5, 13.5, 7, 7, 1.5] },
        { r: [13.5, 13.5, 7, 7, 1.5] }
    ],
    // 基本信息
    profile: [
        { c: [12, 8, 3.4] },
        { d: 'M5 20.2c0-3.5 3.1-5.8 7-5.8s7 2.3 7 5.8' }
    ],
    // 教师画像：证件卡
    teacher: [
        { r: [3, 4.5, 18, 15, 2] },
        { c: [8.5, 10.5, 2] },
        { d: 'M5.5 16.5c0-1.7 1.3-2.7 3-2.7s3 1 3 2.7' },
        { d: 'M14.5 9.5h4M14.5 12.5h4M14.5 15.5h2.5' }
    ],
    // 评价报告
    report: [
        { d: 'M6 3.5h7.5L18 8v12.5H6z' },
        { d: 'M13.5 3.5V8H18' },
        { d: 'M9 12h6M9 15.5h6' }
    ],
    // 成长趋势
    growth: [
        { d: 'M4 16.5l5-5 3.5 3 7-8' },
        { d: 'M15 6.5h5v5' }
    ],
    // 教科研：奖杯
    trophy: [
        { d: 'M8 4.5h8v4.8a4 4 0 0 1-8 0z' },
        { d: 'M8 6H5v1.8a3 3 0 0 0 3 3' },
        { d: 'M16 6h3v1.8a3 3 0 0 1-3 3' },
        { d: 'M12 13.3v3.2' },
        { d: 'M9 20.5h6' },
        { d: 'M10 16.5h4v4h-4z' }
    ],
    // 教师群体
    users: [
        { c: [9, 8, 3] },
        { d: 'M3.5 19.5c0-3 2.5-5 5.5-5s5.5 2 5.5 5' },
        { d: 'M15.5 5.8a3 3 0 0 1 0 4.9' },
        { d: 'M17 14.5c2.3.4 3.8 2 3.8 4.5' }
    ],
    // 预警
    warning: [
        { d: 'M12 4.2l8.6 15.1H3.4z' },
        { d: 'M12 10v4.2' },
        { d: 'M12 17.2v.1' }
    ],
    // 短板分析
    analysis: [
        { d: 'M4 20.5h16' },
        { d: 'M7 20V12' },
        { d: 'M12 20V6' },
        { d: 'M17 20v-5.5' }
    ],
    // 导出
    export: [
        { d: 'M12 15.5V4' },
        { d: 'M8 8l4-4 4 4' },
        { d: 'M5 14.5v5h14v-5' }
    ],
    // 审核
    audit: [
        { r: [5, 4.5, 14, 16, 2] },
        { d: 'M9 4.5V3.5h6v1' },
        { d: 'M8.8 12.5l2.4 2.4 4.5-4.5' }
    ],
    // 数据维护
    tool: [
        { d: 'M14.8 3.6a5 5 0 0 0-5.2 7.9l-5.8 5.8a2.1 2.1 0 0 0 3 3l5.8-5.8a5 5 0 0 0 7.9-5.2l-3.1 3.1-2.4-2.4z' }
    ],
    // 教师信息 / 目录
    directory: [
        { d: 'M3.5 7.5a2 2 0 0 1 2-2h3.8l1.8 2h7.4a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z' }
    ],
    // 归档
    archive: [
        { r: [3.5, 4, 17, 4, 1] },
        { d: 'M5 8v10.5a1.5 1.5 0 0 0 1.5 1.5h11a1.5 1.5 0 0 0 1.5-1.5V8' },
        { d: 'M10 12h4' }
    ],
    // 抽查 / 搜索
    search: [
        { c: [11, 11, 6.2] },
        { d: 'M15.5 15.5L20 20' }
    ],
    // 系统设置
    settings: [
        { c: [12, 12, 3.1] },
        {
            d: 'M19.4 15a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.7 1.7 0 0 0-1.87-.34 1.7 1.7 0 0 0-1.03 1.56V21a2 2 0 1 1-4 0v-.11a1.7 1.7 0 0 0-1.11-1.56 1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.6 15a1.7 1.7 0 0 0-1.56-1.03H3a2 2 0 1 1 0-4h.11A1.7 1.7 0 0 0 4.67 8.9a1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.7 1.7 0 0 0 1.87.34H9a1.7 1.7 0 0 0 1-1.56V3a2 2 0 1 1 4 0v.11a1.7 1.7 0 0 0 1.03 1.56 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.7 1.7 0 0 0-.34 1.87V9a1.7 1.7 0 0 0 1.56 1H21a2 2 0 1 1 0 4h-.11a1.7 1.7 0 0 0-1.49 1z'
        }
    ],
    // 操作日志 / 历史
    logs: [
        { c: [12, 12, 8.5] },
        { d: 'M12 7v5.2l3.2 2' }
    ],
    // 对比分析
    compare: [
        { r: [5, 9, 4, 11, 1] },
        { r: [15, 4, 4, 16, 1] },
        { d: 'M3.5 20.5h17' }
    ]
}

const shapes = computed(() => ICONS[props.name] || ICONS.dashboard)
</script>

<template>
  <svg
    class="app-icon"
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    :stroke-width="strokeWidth"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
    focusable="false"
  >
    <g
      v-for="(s, i) in shapes"
      :key="i"
    >
      <path
        v-if="s.d"
        :d="s.d"
      />
      <circle
        v-if="s.c"
        :cx="s.c[0]"
        :cy="s.c[1]"
        :r="s.c[2]"
      />
      <rect
        v-if="s.r"
        :x="s.r[0]"
        :y="s.r[1]"
        :width="s.r[2]"
        :height="s.r[3]"
        :rx="s.r[4]"
      />
    </g>
  </svg>
</template>

<style scoped>
.app-icon {
    display: block;
    flex-shrink: 0;
}
</style>
