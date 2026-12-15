<script setup>
// @author skye17
// AI 智能点评页签：对话气泡 + 快速提问 + 打字机效果
// askAi / resetChat 由父组件 composable 提供
// chatBox DOM 通过 emit('chat-box-ready', el) 传给父组件，让 composable.scrollChat 能滚动
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { onMounted, ref, watch } from 'vue'

defineOptions({ name: 'PortraitAI' })

defineProps({
    chatMessages: { type: Array, required: true },
    chatInput: { type: String, required: true },
    chatting: { type: Boolean, default: false },
    typing: { type: Boolean, default: false },
    chatMode: { type: String, default: '' },
    quickQuestions: { type: Array, required: true }
})

const emit = defineEmits(['ask', 'reset', 'update:chatInput', 'chat-box-ready'])

const boxEl = ref(null)
onMounted(() => emit('chat-box-ready', boxEl.value))

// 当 DOM 被创建或替换时，通知父组件更新 ref
watch(boxEl, el => {
    if (el) emit('chat-box-ready', el)
})
</script>

<template>
  <section class="card">
    <div class="card__body">
      <div class="toolbar mb-4">
        <div
          class="sec-head"
          style="flex: 1; margin-bottom: 0"
        >
          <span class="sec-no">01</span><span class="sec-head__text">AI 智能点评</span>
        </div>
        <AppTag
          :type="chatMode === 'llm' ? 'warn' : 'navy'"
          :text="chatMode === 'llm' ? '大模型对话' : chatMode === 'rule' ? '规则引擎对话' : '对话中'"
        />
        <button
          class="link-btn ml-3"
          @click="emit('reset')"
        >
          清空对话
        </button>
      </div>

      <div
        ref="boxEl"
        class="chat-box flex flex-col gap-3 mb-4"
      >
        <div
          v-for="(m, i) in chatMessages"
          :key="i"
          class="flex gap-2"
          :class="m.role === 'user' ? 'justify-end' : 'justify-start'"
        >
          <div
            v-if="m.role === 'assistant'"
            class="chat-avatar"
          >
            AI
          </div>
          <div
            class="bubble"
            :class="m.role === 'user' ? 'bubble--user' : 'bubble--ai'"
          >
            {{ m.content }}<span
              v-if="m.typing"
              class="chat-caret"
            >▍</span>
          </div>
        </div>

        <div
          v-if="chatting"
          class="flex gap-2"
        >
          <div class="chat-avatar">
            AI
          </div>
          <div class="bubble bubble--ai muted">
            正在分析该教师的能力数据…
          </div>
        </div>

        <EmptyState
          v-if="!chatMessages.length && !chatting"
          title="暂无对话"
          hint="进入本页签会自动生成一段能力总结，也可以直接提问。"
        />
      </div>

      <div class="flex flex-wrap gap-2 mb-3">
        <button
          v-for="q in quickQuestions"
          :key="q"
          class="chat-quick"
          @click="emit('ask', q)"
        >
          {{ q }}
        </button>
      </div>

      <div class="flex gap-2">
        <input
          :value="chatInput"
          class="input"
          :disabled="chatting"
          placeholder="问点什么，例如：他的科研能力怎么样？"
          @input="emit('update:chatInput', $event.target.value)"
          @keyup.enter="emit('ask', chatInput.trim())"
        />
        <AppButton
          :disabled="chatting || typing || !chatInput.trim()"
          @click="emit('ask', chatInput.trim())"
        >
          发送
        </AppButton>
      </div>

      <p class="hint mt-3">
        回答由{{ chatMode === 'llm' ? '大模型' : '规则引擎' }}基于该教师五维得分生成，仅供教学参考。
      </p>
    </div>
  </section>
</template>

<style scoped>
.chat-box {
    height: 340px;
    overflow-y: auto;
    padding-right: 4px;
}

.chat-avatar {
    width: 28px;
    height: 28px;
    flex-shrink: 0;
    display: grid;
    place-items: center;
    border-radius: 50%;
    background: var(--navy-soft);
    color: var(--navy);
    font-size: 11px;
    font-family: var(--font-mono);
}

.chat-caret {
    color: var(--navy);
    animation: caret-blink 1s steps(2, start) infinite;
}

@keyframes caret-blink {
    to { opacity: 0; }
}

.chat-quick {
    padding: 5px 12px;
    border: 1px solid var(--rule);
    border-radius: var(--radius);
    background: var(--surface-tint);
    color: var(--ink-2);
    font-size: 12px;
    transition: border-color var(--dur-fast) var(--ease-standard), color var(--dur-fast) var(--ease-standard);
}

.chat-quick:hover {
    border-color: var(--navy);
    color: var(--navy);
}
</style>
