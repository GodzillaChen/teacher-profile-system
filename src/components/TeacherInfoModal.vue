<script setup>
// @author skye17
// 教师信息弹窗（对应原 HTML #teacherInfoModal）：新增 / 编辑 / 查看三合一
// 对接真实接口：新增 = POST /api/teachers，编辑 = PUT /api/teachers/{id}
// 表单数据放在 store.teacherForm（字段名与后端 Teacher 实体一致，可直接作请求体）；
// 列表页 watch store.teacherListVersion，保存成功后自动刷新表格
import { computed, ref } from 'vue'
import { store } from '../store.js'
import { addTeacher, updateTeacher } from '../api/teacher.js'
// 下拉选项与真实数据对齐（部门来自动态字典 store.deptList，其余见 src/data/constants.js 注释）
import { titles, educations, certTypes, degrees, studyTypes, employStatuses, politicals, postCategories, teacherTypes } from '../data/constants.js'

// 弹窗类型 → 标题文字
const titleMap = { add: '新增教师信息', edit: '编辑教师信息', view: '查看教师信息' }
// 类型为 ''（隐藏）时兜底显示"教师信息"
const title = computed(() => titleMap[store.teacherInfoModalType] || '教师信息')

// 查看模式：整个表单包在 <fieldset :disabled> 里，一行代码让所有输入框只读
const isView = computed(() => store.teacherInfoModalType === 'view')

// 岗位大类 / 教师类型：仅 1 级（校级 admin）与 2 级（部门管理者 dept）可修改，
// 3 级（教师本人）在这两项上只读（后端同样会强制保留原值，防止绕过前端）
const canEditPost = computed(() => ['admin', 'dept'].includes(store.currentUser?.role))

const saving = ref(false) // 提交中标记：防止连点"保存"重复提交

// 关闭弹窗：类型重置为 ''，外层 v-if 随即隐藏
function close() {
    store.teacherInfoModalType = ''
}

// 保存：新增走 POST，编辑走 PUT；成功后关闭弹窗并发刷新信号
// 后端校验失败（如工号重复）会返回 code != 200，拦截器把它转成 Error 抛到这里
async function save() {
    // 前端先做一层轻校验，减少一次无意义的网络请求
    if (!store.teacherForm.empNo.trim() || !store.teacherForm.name.trim()) {
        alert('工号和姓名为必填项')
        return
    }
    saving.value = true
    try {
        if (store.teacherInfoModalType === 'add') {
            await addTeacher(store.teacherForm, store.currentUser?.userId)
            alert('新增成功')
        } else if (store.teacherInfoModalType === 'edit') {
            await updateTeacher(store.editingTeacherId, store.teacherForm, store.currentUser?.userId)
            alert('保存成功')
        }
        close()
        store.teacherListVersion++ // 通知列表页重新查询
    } catch (e) {
        alert(e.message) // 展示后端的可读错误，如"工号 xxx 已存在，请勿重复添加"
    } finally {
        saving.value = false
    }
}
</script>

<template>
    <!-- Transition name="modal"：遮罩淡入淡出；面板 class="modal-panel" 负责缩放弹出/收回动画 -->
    <Transition name="modal">
        <div v-if="store.teacherInfoModalType" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[720px] max-h-[90vh] overflow-y-auto p-6">
                <div class="text-lg font-bold text-primary mb-4">{{ title }}</div>
                <!-- fieldset disabled：查看模式下整个表单只读，避免给每个输入框写 :disabled -->
                <fieldset :disabled="isView" class="space-y-5">
                    <div>
                        <div class="form-group-title">基本属性</div>
                        <div class="grid grid-cols-3 gap-4">
                            <div><label class="form-label">工号 *</label>
                                <input v-model="store.teacherForm.empNo" type="text" class="form-input" placeholder="如：teacher10">
                            </div>
                            <div><label class="form-label">姓名 *</label>
                                <input v-model="store.teacherForm.name" type="text" class="form-input" placeholder="请输入姓名">
                            </div>
                            <div><label class="form-label">性别</label>
                                <select v-model="store.teacherForm.gender" class="form-input"><option>男</option><option>女</option></select>
                            </div>
                            <div><label class="form-label">职工属性</label>
                                <select v-model="store.teacherForm.employStatus" class="form-input"><option v-for="s in employStatuses" :key="s">{{ s }}</option></select>
                            </div>
                            <div><label class="form-label">民族</label>
                                <input v-model="store.teacherForm.ethnicity" type="text" class="form-input">
                            </div>
                            <div><label class="form-label">政治面貌</label>
                                <select v-model="store.teacherForm.political" class="form-input">
                                    <option v-for="p in politicals" :key="p">{{ p }}</option>
                                </select>
                            </div>
                            <div><label class="form-label">联系电话</label>
                                <input v-model="store.teacherForm.phone" type="text" class="form-input" placeholder="请输入联系电话">
                            </div>
                            <div><label class="form-label">年龄</label>
                                <input v-model.number="store.teacherForm.age" type="number" class="form-input" placeholder="数字" min="18">
                            </div>
                        </div>
                    </div>
                    <div>
                        <div class="form-group-title">工作信息</div>
                        <div class="grid grid-cols-3 gap-4">
                            <div><label class="form-label">入职时间</label>
                                <input v-model="store.teacherForm.employDate" type="date" class="form-input">
                            </div>
                            <div><label class="form-label">离职时间</label>
                                <input v-model="store.teacherForm.quitDate" type="date" class="form-input">
                            </div>
                            <div><label class="form-label">从教年限</label>
                                <input v-model.number="store.teacherForm.teachYears" type="number" class="form-input" placeholder="数字" min="0">
                            </div>
                            <div><label class="form-label">教师序列职称</label>
                                <select v-model="store.teacherForm.title" class="form-input">
                                    <option value="">请选择</option>
                                    <option v-for="t in titles" :key="t">{{ t }}</option>
                                </select>
                            </div>
                            <div><label class="form-label">所属部门</label>
                                <select v-model="store.teacherForm.dept" class="form-input">
                                    <option value="">请选择</option>
                                    <option v-for="d in store.deptList" :key="d">{{ d }}</option>
                                </select>
                            </div>
                            <div><label class="form-label">岗位大类</label>
                                <select v-model="store.teacherForm.postCategory" class="form-input" :disabled="!canEditPost">
                                    <option value="">请选择</option>
                                    <option v-for="c in postCategories" :key="c">{{ c }}</option>
                                </select>
                                <div v-if="!canEditPost" class="text-xs text-gray-400 mt-1">仅校级/部门管理者可修改</div>
                            </div>
                            <div><label class="form-label">教师类型</label>
                                <select v-model="store.teacherForm.teacherType" class="form-input" :disabled="!canEditPost">
                                    <option value="">请选择</option>
                                    <option v-for="t in teacherTypes" :key="t">{{ t }}</option>
                                </select>
                                <div v-if="!canEditPost" class="text-xs text-gray-400 mt-1">仅校级/部门管理者可修改</div>
                            </div>
                            <div><label class="form-label">师德师风</label>
                                <!-- 一票否决：正常记 100 分，存在师德师风问题记 0 分 -->
                                <select v-model.number="store.teacherForm.ethicsIssue" class="form-input">
                                    <option :value="0">正常（100 分）</option>
                                    <option :value="1">存在师德师风问题（0 分）</option>
                                </select>
                            </div>
                            <div><label class="form-label">师德师风问题说明</label>
                                <input v-model="store.teacherForm.ethicsRemark" type="text" class="form-input"
                                    placeholder="选填，如：有偿补课被通报" :disabled="store.teacherForm.ethicsIssue !== 1">
                            </div>
                        </div>
                    </div>
                    <div>
                        <div class="form-group-title">资质证书</div>
                        <div class="grid grid-cols-2 gap-4">
                            <div><label class="form-label">教师资格证类型</label>
                                <select v-model="store.teacherForm.teachCert" class="form-input">
                                    <option value="">请选择</option>
                                    <option v-for="c in certTypes" :key="c">{{ c }}</option>
                                </select>
                            </div>
                            <div><label class="form-label">职业资格证书</label>
                                <input v-model="store.teacherForm.jobCert" type="text" class="form-input" placeholder="如：高级工程师">
                            </div>
                        </div>
                    </div>
                    <div>
                        <div class="form-group-title">学历信息</div>
                        <div class="grid grid-cols-3 gap-4">
                            <div><label class="form-label">最高学历</label>
                                <select v-model="store.teacherForm.education" class="form-input">
                                    <option value="">请选择</option>
                                    <option v-for="e in educations" :key="e">{{ e }}</option>
                                </select>
                            </div>
                            <div><label class="form-label">学位</label>
                                <select v-model="store.teacherForm.degree" class="form-input">
                                    <option value="">请选择</option>
                                    <option v-for="d in degrees" :key="d">{{ d }}</option>
                                </select>
                            </div>
                            <div><label class="form-label">学习性质</label>
                                <select v-model="store.teacherForm.studyType" class="form-input">
                                    <option value="">请选择</option>
                                    <option v-for="s in studyTypes" :key="s">{{ s }}</option>
                                </select>
                            </div>
                            <div class="col-span-2"><label class="form-label">毕业学校</label>
                                <input v-model="store.teacherForm.graduateSchool" type="text" class="form-input">
                            </div>
                            <div><label class="form-label">所学专业</label>
                                <input v-model="store.teacherForm.major" type="text" class="form-input">
                            </div>
                        </div>
                    </div>
                </fieldset>
                <div class="flex justify-end gap-3 mt-6 pt-4 border-t border-border-light">
                    <button class="btn-outline" @click="close">取消</button>
                    <!-- 查看模式只显示"关闭"；新增/编辑显示"保存"，提交期间禁用防连点 -->
                    <button v-if="isView" class="btn-primary" @click="close">关闭</button>
                    <button v-else class="btn-primary" :disabled="saving" @click="save">{{ saving ? '保存中...' : '保存' }}</button>
                </div>
            </div>
        </div>
    </Transition>
</template>
