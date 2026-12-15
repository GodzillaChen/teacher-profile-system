<script setup>
// @author skye17
// 驳回原因弹窗：审核类操作统一用它替代原生 prompt
import { ref, watch } from 'vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'

const props = defineProps({
    open: Boolean,
    title: { type: String, default: '填写驳回原因' },
    sub: { type: String, default: '' }
})
const emit = defineEmits(['update:open', 'confirm'])

const reason = ref('')

watch(() => props.open, open => {
    if (open) reason.value = ''
})

function close() {
    emit('update:open', false)
}

function submit() {
    if (!reason.value.trim()) return
    emit('confirm', reason.value.trim())
}
</script>

<template>
  <AppModal
    :open="open"
    :title="title"
    :sub="sub"
    width="480px"
    @update:open="close"
  >
    <label class="field-label">驳回原因 *</label>
    <textarea
      v-model="reason"
      class="textarea"
      rows="3"
      placeholder="请说明需要教师修改的内容，教师可据此补充后重新提交"
    ></textarea>
    <div class="hint mt-2">
      原因会展示给提交人，请尽量具体。
    </div>

    <template #footer>
      <AppButton
        variant="outline"
        @click="close"
      >
        取消
      </AppButton>
      <AppButton
        variant="danger"
        :disabled="!reason.trim()"
        @click="submit"
      >
        确认驳回
      </AppButton>
    </template>
  </AppModal>
</template>
