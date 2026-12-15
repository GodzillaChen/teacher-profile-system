<script setup>
// @author skye17
// 能力画像页签：五维进度条 + 能力标签 + 评分规则弹窗（弹窗由父组件托管）
import AppTag from '@/components/ui/AppTag.vue'

defineOptions({ name: 'PortraitAbility' })

defineProps({
    dimensions: { type: Array, required: true },
    scores: { type: Array, required: true },
    hasScore: { type: Array, required: true },
    abilityTags: { type: Array, required: true }
})

defineEmits(['open-rule'])

function scoreTone(s) {
    if (s < 60) return 'is-danger'
    if (s < 70) return 'is-warn'
    if (s < 75) return 'is-brass'
    return 'is-ok'
}
</script>

<template>
  <div class="grid grid-cols-1 lg:grid-cols-2 gap-5">
    <section class="card">
      <div class="card__body">
        <div class="toolbar mb-3">
          <div
            class="sec-head"
            style="flex: 1; margin-bottom: 0"
          >
            <span class="sec-no">01</span><span class="sec-head__text">五维能力得分</span>
          </div>
          <button
            class="link-btn"
            @click="$emit('open-rule')"
          >
            评分规则说明
          </button>
        </div>
        <div class="flex flex-col gap-4">
          <div
            v-for="(d, i) in dimensions"
            :key="d"
          >
            <div class="flex items-baseline justify-between mb-1.5">
              <span>{{ d }}</span>
              <span
                v-if="!hasScore[i]"
                class="hint"
              >待评价</span>
              <span
                v-else
                class="mono"
                style="color: var(--navy); font-weight: 600"
              >
                {{ scores[i] }} 分
                <span
                  v-if="d === '师德师风' && scores[i] === 0"
                  class="tag tag--danger ml-1"
                >师德师风问题 · 一票否决</span>
              </span>
            </div>
            <div class="progress">
              <div
                class="progress__fill"
                :class="scoreTone(scores[i])"
                :style="{ width: (hasScore[i] ? scores[i] : 0) + '%' }"
              ></div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="card">
      <div class="card__body">
        <div class="sec-head">
          <span class="sec-no">02</span><span class="sec-head__text">能力标签</span>
        </div>
        <div class="flex flex-wrap gap-2">
          <AppTag
            v-for="t in abilityTags"
            :key="t"
            type="navy"
            :text="t"
          />
        </div>
        <p class="hint mt-4">
          标签依据五维得分与培训、成果、任务数据生成，用于快速了解能力结构。
        </p>
      </div>
    </section>
  </div>
</template>
