<script setup>
// @author skye17
// 修改密码弹窗（对应原 HTML #pwdModal）
// 显隐由 store.showPwdModal 控制；提交后调用 /api/auth/change-password 校验原密码并更新
import { ref } from 'vue'
import { store } from '../store.js'
import { changePassword } from '../api/user.js'

const oldPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const saving = ref(false)

// 关闭弹窗并清空输入，避免下次打开残留上一次的密码
function close() {
    store.showPwdModal = false
    oldPassword.value = ''
    newPassword.value = ''
    confirmPassword.value = ''
}

async function submit() {
    if (!oldPassword.value || !newPassword.value) {
        alert('请填写原密码和新密码')
        return
    }
    if (newPassword.value.length < 6) {
        alert('新密码不能少于 6 位')
        return
    }
    if (newPassword.value !== confirmPassword.value) {
        alert('两次输入的新密码不一致')
        return
    }
    saving.value = true
    try {
        await changePassword({
            oldPassword: oldPassword.value,
            newPassword: newPassword.value
        })
        alert('密码修改成功，请使用新密码登录')
        close()
    } catch (e) {
        alert(e.message) // 后端提示：原密码不正确 / 新密码不能少于 6 位 等
    } finally {
        saving.value = false
    }
}
</script>

<template>
    <!-- Transition name="modal"：遮罩淡入淡出；面板 class="modal-panel" 负责缩放弹出/收回动画 -->
    <Transition name="modal">
        <div v-if="store.showPwdModal" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-96 p-6">
                <div class="text-lg font-bold text-primary mb-4">修改密码</div>
                <div class="space-y-4">
                    <div>
                        <label class="form-label">原密码</label>
                        <input v-model="oldPassword" type="password" class="form-input" autocomplete="current-password">
                    </div>
                    <div>
                        <label class="form-label">新密码</label>
                        <input v-model="newPassword" type="password" class="form-input" autocomplete="new-password">
                        <div class="text-xs text-gray-400 mt-1">不少于 6 位</div>
                    </div>
                    <div>
                        <label class="form-label">确认新密码</label>
                        <input v-model="confirmPassword" type="password" class="form-input" autocomplete="new-password"
                            @keyup.enter="submit">
                    </div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" :disabled="saving" @click="close">取消</button>
                    <button class="btn-primary" :disabled="saving" @click="submit">
                        {{ saving ? '提交中...' : '确定' }}
                    </button>
                </div>
            </div>
        </div>
    </Transition>
</template>
