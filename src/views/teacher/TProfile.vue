<script setup>
// @author skye17
// 教师端 - 基本信息
// 登录账号（empNo）关联教师档案，进入页面按工号拉取；编辑走统一的教师档案弹窗
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppButton from '@/components/ui/AppButton.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import TeacherInfoModal from '@/components/domain/TeacherInfoModal.vue'
import { getTeacherByEmpNo } from '@/api/teacher'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

defineOptions({ name: 'TeacherProfile' })

const auth = useAuthStore()
const ui = useUiStore()

const profile = ref({})
const loading = ref(false)
const editOpen = ref(false)

async function load() {
    const empNo = auth.empNo
    if (!empNo) {
        profile.value = {}
        return
    }
    loading.value = true
    try {
        profile.value = await getTeacherByEmpNo(empNo)
    } catch (e) {
        profile.value = {}
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}

function openEdit() {
    if (!profile.value.id) {
        ui.warn('当前账号未关联教师档案，无法编辑')
        return
    }
    editOpen.value = true
}

// 基本属性
const basicFields = [
    { label: '职工属性', key: 'employStatus' },
    { label: '姓名', key: 'name' },
    { label: '性别', key: 'gender' },
    { label: '民族', key: 'ethnicity' },
    { label: '政治面貌', key: 'political' },
    { label: '联系电话', key: 'phone' },
    { label: '年龄', key: 'age', suffix: ' 岁' }
]

// 工作信息（师德师风一票否决：正常 100 分 / 存在问题 0 分）
const workFields = [
    { label: '入职时间', key: 'employDate' },
    { label: '离职时间', key: 'quitDate' },
    { label: '从教年限', key: 'teachYears', suffix: ' 年' },
    { label: '教师序列职称', key: 'title' },
    { label: '所属部门', key: 'dept' },
    { label: '岗位大类', key: 'postCategory' },
    { label: '教师类型', key: 'teacherType' },
    { label: '师德师风', key: 'ethicsIssue', format: p => (p.ethicsIssue === 1 ? '存在师德师风问题（0 分）' : '正常（100 分）') }
]

// 资质证书
const certFields = [
    { label: '教师资格证类型', key: 'teachCert' },
    { label: '职业资格证书', key: 'jobCert' }
]

// 学历信息
const eduFields = [
    { label: '最高学历', key: 'education' },
    { label: '学位', key: 'degree' },
    { label: '学习性质', key: 'studyType' },
    { label: '所学专业', key: 'major' },
    { label: '毕业学校', key: 'graduateSchool' }
]

function show(f, p) {
    if (f.format) return f.format(p)
    const value = p[f.key]
    // 0 是有效值（如从教年限、年龄），不能按空值处理
    if (value === null || value === undefined || value === '') return '-'
    return `${value}${f.suffix || ''}`
}

onMounted(load)
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="基本信息"
      sub="查看与维护个人档案，档案数据由学校统一维护"
    >
      <template #actions>
        <AppButton
          variant="outline"
          :disabled="!profile.id"
          @click="openEdit"
        >
          编辑档案
        </AppButton>
      </template>
    </PageHeader>

    <div
      v-if="loading"
      class="card"
    >
      <LoadingBlock :rows="8" />
    </div>

    <div
      v-else-if="!profile.id"
      class="card"
    >
      <EmptyState
        title="尚未关联教师档案"
        hint="当前账号未绑定教师工号，档案信息无法展示；如需维护请联系校级管理员。"
      />
    </div>

    <template v-else>
      <section class="card mb-5">
        <div class="card__body">
          <div class="sec-head">
            <span class="sec-no">01</span><span class="sec-head__text">基本属性</span>
          </div>
          <div class="detail-grid">
            <div
              v-for="f in basicFields"
              :key="f.key"
              class="field"
            >
              <div class="field__label">
                {{ f.label }}
              </div>
              <div class="field__value">
                {{ show(f, profile) }}
              </div>
            </div>
          </div>
        </div>
      </section>

      <section class="card mb-5">
        <div class="card__body">
          <div class="sec-head">
            <span class="sec-no">02</span><span class="sec-head__text">工作信息</span>
          </div>
          <div class="detail-grid">
            <div
              v-for="f in workFields"
              :key="f.key"
              class="field"
            >
              <div class="field__label">
                {{ f.label }}
              </div>
              <div class="field__value">
                {{ show(f, profile) }}
              </div>
            </div>
          </div>
        </div>
      </section>

      <section class="card mb-5">
        <div class="card__body">
          <div class="sec-head">
            <span class="sec-no">03</span><span class="sec-head__text">资质证书</span>
          </div>
          <div class="detail-grid">
            <div
              v-for="f in certFields"
              :key="f.key"
              class="field"
            >
              <div class="field__label">
                {{ f.label }}
              </div>
              <div class="field__value">
                {{ show(f, profile) }}
              </div>
            </div>
          </div>
        </div>
      </section>

      <section class="card">
        <div class="card__body">
          <div class="sec-head">
            <span class="sec-no">04</span><span class="sec-head__text">学历信息</span>
          </div>
          <div class="detail-grid">
            <div
              v-for="f in eduFields"
              :key="f.key"
              class="field"
            >
              <div class="field__label">
                {{ f.label }}
              </div>
              <div class="field__value">
                {{ show(f, profile) }}
              </div>
            </div>
          </div>
        </div>
      </section>
    </template>

    <TeacherInfoModal
      v-model:open="editOpen"
      mode="edit"
      :teacher="profile"
      @saved="load"
    />
  </div>
</template>
