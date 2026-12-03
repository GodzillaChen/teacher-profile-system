<script setup>
// @author skye17
// 新增账号弹窗（对应原 HTML #addUserModal）
// 已接入后端 POST /api/users：提交成功后触发 userListVersion 刷新信号，
// 账号管理页 watch 到变化自动重新查询（弹窗与列表页解耦，互不依赖）
import { reactive, ref } from 'vue'
import { store } from '../store.js'
import { addUser } from '../api/user.js'

// 表单数据：初始密码默认 123456（与演示账号保持一致）
const form = reactive({
    userId: '',               // 登录工号（唯一）
    name: '',                 // 姓名
    dept: store.deptList[0],  // 所属部门（默认第一个部门，动态字典由全局状态提供）
    role: 'teacher',          // 角色权限（value 是后端约定的英文标识）
    password: '123456'        // 初始密码
})
const submitting = ref(false) // 提交中标记：防止连点重复提交

// 关闭弹窗
function close() {
    store.showAddUserModal = false
}

// 提交新增：必填校验 → 调后端 → 成功后刷新列表并关闭弹窗
async function submit() {
    if (!form.userId.trim() || !form.name.trim()) { alert('登录工号和姓名为必填项'); return }
    if (!form.password.trim()) { alert('请设置初始密码'); return }
    submitting.value = true
    try {
        await addUser({ ...form, userId: form.userId.trim(), name: form.name.trim() }, store.currentUser?.userId)
        alert('新增账号成功')
        store.userListVersion++ // 通知账号管理页刷新
        close()
    } catch (e) {
        alert(e.message) // 后端提示：工号已存在 / 角色非法 等
    } finally {
        submitting.value = false
    }
}
</script>

<template>
    <!-- Transition name="modal"：遮罩淡入淡出；面板 class="modal-panel" 负责缩放弹出/收回动画 -->
    <Transition name="modal">
        <div v-if="store.showAddUserModal" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[500px] p-6">
                <div class="text-lg font-bold text-primary mb-4">新增账号</div>
                <div class="space-y-4">
                    <div class="grid grid-cols-2 gap-4">
                        <div><label class="block text-sm text-gray-600 mb-1">登录工号 *</label><input type="text" v-model="form.userId" placeholder="如 teacher06" class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary"></div>
                        <div><label class="block text-sm text-gray-600 mb-1">姓名 *</label><input type="text" v-model="form.name" placeholder="请输入姓名" class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary"></div>
                    </div>
                    <div class="grid grid-cols-2 gap-4">
                        <div><label class="block text-sm text-gray-600 mb-1">所属部门</label>
                            <select v-model="form.dept" class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary">
                                <option v-for="d in store.deptList" :key="d" :value="d">{{ d }}</option>
                            </select>
                        </div>
                        <div><label class="block text-sm text-gray-600 mb-1">角色权限 *</label>
                            <!-- 三级权限规则：页面只能创建下面两级（校级账号由种子数据维护） -->
                            <select v-model="form.role" class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary">
                                <option value="teacher">青年教师</option>
                                <option value="dept">部门管理者</option>
                            </select>
                        </div>
                    </div>
                    <div><label class="block text-sm text-gray-600 mb-1">初始密码 *</label><input type="text" v-model="form.password" class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary"></div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" @click="close">取消</button>
                    <button class="btn-primary" :disabled="submitting" @click="submit">{{ submitting ? '提交中...' : '确定' }}</button>
                </div>
            </div>
        </div>
    </Transition>
</template>
