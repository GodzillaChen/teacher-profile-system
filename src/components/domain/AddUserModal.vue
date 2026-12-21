<script setup>
// @author skye17
// 新增账号：只允许创建青年教师 / 部门管理者 / 人事管理员三级（校级账号由种子数据维护）
import { reactive, ref, watch } from 'vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { addUser } from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

const props = defineProps({ open: Boolean })
const emit = defineEmits(['update:open', 'created'])

const auth = useAuthStore()
const ui = useUiStore()
const submitting = ref(false)

const form = reactive({ userId: '', name: '', dept: '', role: 'teacher', password: '123456' })

watch(() => props.open, open => {
    if (!open) return
    Object.assign(form, { userId: '', name: '', dept: auth.deptList[0] || '', role: 'teacher', password: '123456' })
})

function close() {
    emit('update:open', false)
}

async function submit() {
    if (!form.userId.trim() || !form.name.trim()) {
        ui.warn('登录工号与姓名为必填项')
        return
    }
    if (!form.password.trim()) {
        ui.warn('请设置初始密码')
        return
    }
    submitting.value = true
    try {
        await addUser({ ...form, userId: form.userId.trim(), name: form.name.trim() }, auth.user?.userId)
        ui.success('账号已创建')
        close()
        emit('created')
    } catch (e) {
        ui.error(e.message)
    } finally {
        submitting.value = false
    }
}
</script>

<template>
  <AppModal
    :open="open"
    title="新增账号"
    sub="账号与教师档案通过工号关联，工号需与档案一致"
    width="520px"
    @update:open="close"
  >
    <div class="space-y-4">
      <div class="grid grid-cols-2 gap-4">
        <div>
          <label class="field-label">登录工号 *</label>
          <input
            v-model="form.userId"
            class="input"
            placeholder="如：teacher06"
          >
        </div>
        <div>
          <label class="field-label">姓名 *</label>
          <input
            v-model="form.name"
            class="input"
            placeholder="请输入姓名"
          >
        </div>
      </div>
      <div class="grid grid-cols-2 gap-4">
        <div>
          <label class="field-label">所属部门</label>
          <select
            v-model="form.dept"
            class="select"
          >
            <option
              v-for="d in auth.deptList"
              :key="d"
              :value="d"
            >
              {{ d }}
            </option>
          </select>
        </div>
        <div>
          <label class="field-label">角色权限 *</label>
          <select
            v-model="form.role"
            class="select"
          >
            <option value="teacher">
              青年教师
            </option>
            <option value="dept">
              部门管理者
            </option>
            <option value="hr">
              人事管理员
            </option>
          </select>
        </div>
      </div>
      <div>
        <label class="field-label">初始密码 *</label>
        <input
          v-model="form.password"
          class="input"
        >
        <div class="hint mt-1">
          建议首次登录后由本人修改
        </div>
      </div>
    </div>

    <template #footer>
      <AppButton
        variant="outline"
        @click="close"
      >
        取消
      </AppButton>
      <AppButton
        :loading="submitting"
        @click="submit"
      >
        创建账号
      </AppButton>
    </template>
  </AppModal>
</template>
