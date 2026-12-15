<script setup>
// @author skye17
// 修改密码弹窗：原密码校验 + 两次新密码一致 + 最短长度
import { ref, watch } from 'vue'
import { changePassword } from '@/api/user'
import { useUiStore } from '@/stores/ui'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'

const props = defineProps({ open: Boolean })
const emit = defineEmits(['update:open'])

const ui = useUiStore()
const oldPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const saving = ref(false)

// 每次打开都清空，避免上次输入的密码残留
watch(() => props.open, open => {
    if (open) {
        oldPassword.value = ''
        newPassword.value = ''
        confirmPassword.value = ''
    }
})

async function submit() {
    if (!oldPassword.value || !newPassword.value) {
        ui.warn('请填写原密码与新密码')
        return
    }
    if (newPassword.value.length < 6) {
        ui.warn('新密码不能少于 6 位')
        return
    }
    if (newPassword.value !== confirmPassword.value) {
        ui.warn('两次输入的新密码不一致')
        return
    }
    saving.value = true
    try {
        await changePassword({ oldPassword: oldPassword.value, newPassword: newPassword.value })
        ui.success('密码已修改，下次登录请使用新密码')
        emit('update:open', false)
    } catch (e) {
        ui.error(e.message)
    } finally {
        saving.value = false
    }
}
</script>

<template>
  <AppModal
    :open="open"
    title="修改密码"
    sub="修改成功后当前登录仍然有效"
    width="420px"
    @update:open="emit('update:open', $event)"
  >
    <div style="display: flex; flex-direction: column; gap: 14px">
      <div>
        <label class="field-label">原密码</label>
        <input
          v-model="oldPassword"
          type="password"
          class="input"
          autocomplete="current-password"
        />
      </div>
      <div>
        <label class="field-label">新密码（至少 6 位）</label>
        <input
          v-model="newPassword"
          type="password"
          class="input"
          autocomplete="new-password"
        />
      </div>
      <div>
        <label class="field-label">确认新密码</label>
        <input
          v-model="confirmPassword"
          type="password"
          class="input"
          autocomplete="new-password"
          @keyup.enter="submit"
        />
      </div>
    </div>

    <template #footer>
      <AppButton
        variant="ghost"
        @click="emit('update:open', false)"
      >
        取消
      </AppButton>
      <AppButton
        :loading="saving"
        @click="submit"
      >
        确认修改
      </AppButton>
    </template>
  </AppModal>
</template>
