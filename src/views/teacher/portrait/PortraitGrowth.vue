<script setup>
// @author skye17
// 成长轨迹页签：时间线展示
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'

defineOptions({ name: 'PortraitGrowth' })

const props = defineProps({
    trackEvents: { type: Array, default: () => [] }
})
</script>

<template>
  <section class="card">
    <div class="card__body">
      <div class="sec-head">
        <span class="sec-no">01</span><span class="sec-head__text">成长轨迹</span>
      </div>
      <div
        v-if="props.trackEvents.length"
        class="timeline"
      >
        <div
          v-for="(e, i) in props.trackEvents"
          :key="i"
          class="timeline__item"
        >
          <div class="flex items-center gap-3">
            <span class="timeline__date">{{ e.date }}</span>
            <AppTag
              v-if="e.tag"
              type="navy"
              :text="e.tag"
            />
          </div>
          <div class="timeline__title">
            {{ e.title }}
          </div>
          <div class="timeline__desc">
            {{ e.desc }}
          </div>
        </div>
      </div>
      <EmptyState
        v-else
        title="暂无成长轨迹"
        hint="培训记录与关键节点会按时间倒序汇总在这里。"
      />
    </div>
  </section>
</template>
