<script setup>
// @author skye17
// 教师档案弹窗：新增 / 编辑 / 查看三合一
// 由页面通过 v-model:open 控制显隐，数据通过 teacher 属性传入，
// 保存成功后 emit('saved') 由页面刷新列表——弹窗不直接依赖任何页面的状态
import { computed, reactive, ref, watch } from 'vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { addTeacher, updateTeacher } from '@/api/teacher'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import {
    titles, educations, certTypes, degrees, studyTypes,
    employStatuses, politicals, postCategories, teacherTypes
} from '@/data/constants'

const props = defineProps({
    open: Boolean,
    mode: { type: String, default: 'add' }, // add / edit / view
    teacher: { type: Object, default: () => ({}) }
})
const emit = defineEmits(['update:open', 'saved'])

const auth = useAuthStore()
const ui = useUiStore()

const EMPTY = {
    id: null, status: 1, createTime: undefined, updateTime: undefined,
    empNo: '', name: '', gender: '男', age: null, ethnicity: '汉族',
    political: '群众', phone: '', employDate: '', quitDate: '',
    teachYears: null, title: '', dept: '', employStatus: '在职',
    postCategory: '', teacherType: '', ethicsIssue: 0, ethicsRemark: '',
    teachCert: '', jobCert: '', education: '', degree: '',
    studyType: '', graduateSchool: '', major: ''
}

const form = reactive({ ...EMPTY })
const saving = ref(false)

const title = computed(() => ({ add: '新增教师档案', edit: '编辑教师档案', view: '教师档案' }[props.mode] || '教师档案'))
const isView = computed(() => props.mode === 'view')
// 岗位大类 / 教师类型只对校级与部门管理者开放（后端同样会强制校验）
const canEditPost = computed(() => ['admin', 'dept'].includes(auth.role))

// 打开时回填：先清空再合并，避免上一次的残留字段混进这次表单
watch(() => props.open, open => {
    if (!open) return
    Object.keys(form).forEach(k => delete form[k])
    Object.assign(form, EMPTY, props.mode === 'add' ? {} : props.teacher)
})

function close() {
    emit('update:open', false)
}

async function save() {
    if (!String(form.empNo || '').trim() || !String(form.name || '').trim()) {
        ui.warn('工号与姓名为必填项')
        return
    }
    saving.value = true
    try {
        if (props.mode === 'add') {
            await addTeacher(form, auth.user?.userId)
            ui.success('教师档案已新增')
        } else {
            await updateTeacher(props.teacher.id, form, auth.user?.userId)
            ui.success('档案已保存')
        }
        close()
        emit('saved')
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
    :title="title"
    width="760px"
    @update:open="close"
  >
    <fieldset
      :disabled="isView"
      class="space-y-6"
    >
      <section>
        <div class="sec-head">
          <span class="sec-no">01</span><span class="sec-head__text">基本属性</span>
        </div>
        <div class="grid grid-cols-3 gap-4">
          <div>
            <label class="field-label">工号 *</label>
            <input
              v-model="form.empNo"
              class="input"
              placeholder="如：teacher10"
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
          <div>
            <label class="field-label">性别</label>
            <select
              v-model="form.gender"
              class="select"
            >
              <option>男</option>
              <option>女</option>
            </select>
          </div>
          <div>
            <label class="field-label">职工属性</label>
            <select
              v-model="form.employStatus"
              class="select"
            >
              <option
                v-for="s in employStatuses"
                :key="s"
              >
                {{ s }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">民族</label>
            <input
              v-model="form.ethnicity"
              class="input"
            >
          </div>
          <div>
            <label class="field-label">政治面貌</label>
            <select
              v-model="form.political"
              class="select"
            >
              <option
                v-for="p in politicals"
                :key="p"
              >
                {{ p }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">联系电话</label>
            <input
              v-model="form.phone"
              class="input"
              placeholder="请输入联系电话"
            >
          </div>
          <div>
            <label class="field-label">年龄</label>
            <input
              v-model.number="form.age"
              type="number"
              min="18"
              class="input"
              placeholder="数字"
            >
          </div>
        </div>
      </section>

      <section>
        <div class="sec-head">
          <span class="sec-no">02</span><span class="sec-head__text">工作信息</span>
        </div>
        <div class="grid grid-cols-3 gap-4">
          <div>
            <label class="field-label">入职时间</label>
            <input
              v-model="form.employDate"
              type="date"
              class="input"
            >
          </div>
          <div>
            <label class="field-label">离职时间</label>
            <input
              v-model="form.quitDate"
              type="date"
              class="input"
            >
          </div>
          <div>
            <label class="field-label">从教年限</label>
            <input
              v-model.number="form.teachYears"
              type="number"
              min="0"
              class="input"
              placeholder="数字"
            >
          </div>
          <div>
            <label class="field-label">教师序列职称</label>
            <select
              v-model="form.title"
              class="select"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="t in titles"
                :key="t"
              >
                {{ t }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">所属部门</label>
            <select
              v-model="form.dept"
              class="select"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="d in auth.deptList"
                :key="d"
              >
                {{ d }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">岗位大类</label>
            <select
              v-model="form.postCategory"
              class="select"
              :disabled="!canEditPost"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="c in postCategories"
                :key="c"
              >
                {{ c }}
              </option>
            </select>
            <div
              v-if="!canEditPost"
              class="hint mt-1"
            >
              仅校级 / 部门管理者可改
            </div>
          </div>
          <div>
            <label class="field-label">教师类型</label>
            <select
              v-model="form.teacherType"
              class="select"
              :disabled="!canEditPost"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="t in teacherTypes"
                :key="t"
              >
                {{ t }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">师德师风</label>
            <select
              v-model.number="form.ethicsIssue"
              class="select"
            >
              <option :value="0">
                正常（100 分）
              </option>
              <option :value="1">
                存在问题（一票否决）
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">问题说明</label>
            <input
              v-model="form.ethicsRemark"
              class="input"
              :disabled="form.ethicsIssue !== 1"
              placeholder="选填，如：有偿补课被通报"
            >
          </div>
        </div>
      </section>

      <section>
        <div class="sec-head">
          <span class="sec-no">03</span><span class="sec-head__text">资质与学历</span>
        </div>
        <div class="grid grid-cols-3 gap-4">
          <div>
            <label class="field-label">教师资格证</label>
            <select
              v-model="form.teachCert"
              class="select"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="c in certTypes"
                :key="c"
              >
                {{ c }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">职业资格证书</label>
            <input
              v-model="form.jobCert"
              class="input"
              placeholder="如：高级工程师"
            >
          </div>
          <div>
            <label class="field-label">最高学历</label>
            <select
              v-model="form.education"
              class="select"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="e in educations"
                :key="e"
              >
                {{ e }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">学位</label>
            <select
              v-model="form.degree"
              class="select"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="d in degrees"
                :key="d"
              >
                {{ d }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">学习性质</label>
            <select
              v-model="form.studyType"
              class="select"
            >
              <option value="">
                请选择
              </option>
              <option
                v-for="s in studyTypes"
                :key="s"
              >
                {{ s }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">所学专业</label>
            <input
              v-model="form.major"
              class="input"
            >
          </div>
          <div class="col-span-2">
            <label class="field-label">毕业学校</label>
            <input
              v-model="form.graduateSchool"
              class="input"
            >
          </div>
        </div>
      </section>
    </fieldset>

    <template #footer>
      <AppButton
        variant="outline"
        @click="close"
      >
        {{ isView ? '关闭' : '取消' }}
      </AppButton>
      <AppButton
        v-if="!isView"
        :loading="saving"
        @click="save"
      >
        保存
      </AppButton>
    </template>
  </AppModal>
</template>
