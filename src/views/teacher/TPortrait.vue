<script setup>
// @author skye17
// 教师端 - 教师画像（精简版：数据/业务逻辑全部下沉到 usePortrait composable）
// 三种查看场景：
//   1. 教师本人登录（无 emp-no）→ 看自己
//   2. 管理端抽查弹窗（传 emp-no + embedded）→ 看指定教师，不渲染页头
//   3. 管理账号独立进入（无 emp-no 且无个人工号）→ 顶部下拉选择教师
import { ref, reactive, watch, onMounted } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppTabs from '@/components/ui/AppTabs.vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { fileDownloadUrl } from '@/api/achievement'
import { eduFileDownloadUrl } from '@/api/eduRecord'
import { monthlyHoursTemplateUrl } from '@/api/monthlyHours'
import { usePortrait } from '@/composables/usePortrait'
import PortraitTraining from './portrait/PortraitTraining.vue'
import PortraitGrowth from './portrait/PortraitGrowth.vue'
import PortraitHours from './portrait/PortraitHours.vue'
import PortraitAbility from './portrait/PortraitAbility.vue'
import PortraitAchievement from './portrait/PortraitAchievement.vue'
import PortraitTask from './portrait/PortraitTask.vue'
import PortraitAI from './portrait/PortraitAI.vue'

defineOptions({ name: 'TeacherPortrait' })

const props = defineProps({
    empNo: { type: String, default: '' },
    embedded: { type: Boolean, default: false }
})

const tabs = [
    { key: 'training', name: '培训数据' },
    { key: 'track', name: '成长轨迹' },
    { key: 'hours', name: '课时汇总' },
    { key: 'portrait', name: '能力画像' },
    { key: 'achievement', name: '教科研成果' },
    { key: 'plan', name: '计划任务' },
    { key: 'ai', name: 'AI 智能点评' }
]
const activeTab = ref('training')
const activeMetric = ref('hour')

// reactive 包装：composable 返回的是一组 ref，模板里直接写 p.xxx 需要自动解包，
// 否则 p.infoFields 之类的 ComputedRef 会被当普通对象遍历，导致渲染崩溃
const p = reactive(usePortrait({ empNo: props.empNo, embedded: props.embedded }))

// AI chatBox DOM 由子组件回传后，写回 composable 里的 ref，让 scrollChat 能滚动
function onChatBoxReady(el) { p.chatBox = el }

// 监听外部参数变化重新拉数据
watch(() => p.selectedEmpNo, p.load)
watch(() => props.empNo, p.load)

onMounted(async () => {
    await p.setup()
    p.watchActiveTab(activeTab)
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      v-if="!props.embedded"
      title="教师画像"
      :sub="p.isOwn ? '个人档案、培训学时与能力画像一屏掌握' : props.empNo ? '教师个体画像详情' : '全校教师档案、培训学时与能力画像查询'"
    >
      <template #actions>
        <div
          v-if="p.showSelector"
          class="toolbar"
        >
          <span class="hint">查看教师</span>
          <select
            v-model="p.selectedEmpNo"
            class="select"
            style="width: 240px"
          >
            <option
              v-for="t in p.teacherOptions"
              :key="t.empNo"
              :value="t.empNo"
            >
              {{ t.empNo }} · {{ t.name }}（{{ t.dept }}）
            </option>
          </select>
        </div>
      </template>
    </PageHeader>

    <!-- 弹窗内（embedded）且无个人工号时，仍提供教师选择 -->
    <div
      v-if="props.embedded && p.showSelector"
      class="toolbar mb-4"
    >
      <span class="hint">查看教师</span>
      <select
        v-model="p.selectedEmpNo"
        class="select"
        style="width: 240px"
      >
        <option
          v-for="t in p.teacherOptions"
          :key="t.empNo"
          :value="t.empNo"
        >
          {{ t.empNo }} · {{ t.name }}（{{ t.dept }}）
        </option>
      </select>
    </div>

    <!-- 资料卡 -->
    <section class="card mb-5">
      <div class="portrait-banner">
        <div class="portrait-banner__avatar">
          暂无照片
        </div>
        <div class="portrait-banner__main">
          <div class="portrait-banner__name">
            {{ p.teacher.name || '-' }}
          </div>
          <div class="portrait-banner__meta">
            <span>职称 {{ p.teacher.title || '-' }}</span>
            <span>部门 {{ p.teacher.dept || '-' }}</span>
            <span class="mono">工号 {{ p.teacher.empNo || '-' }}</span>
          </div>
        </div>
        <span class="portrait-banner__badge">{{ p.teacher.employStatus || '在职' }}</span>
      </div>
      <div class="card__body">
        <div class="detail-grid">
          <div
            v-for="f in p.infoFields"
            :key="f.label"
            class="field"
          >
            <div class="field__label">
              {{ f.label }}
            </div>
            <div class="field__value">
              {{ f.value || '无' }}
            </div>
          </div>
        </div>
      </div>
    </section>

    <div
      v-if="p.profileError"
      class="note mb-4"
    >
      {{ p.profileError }}
    </div>
    <div
      v-if="p.error"
      class="note note--danger mb-4"
    >
      {{ p.error }}
    </div>

    <AppTabs
      v-model="activeTab"
      :items="tabs"
    />

    <div
      v-if="p.loading"
      class="card"
    >
      <LoadingBlock :rows="8" />
    </div>

    <template v-else>
      <!-- 培训数据 -->
      <PortraitTraining
        v-if="activeTab === 'training'"
        :profile="p.profile"
        :active-metric="activeMetric"
        :continuing="p.profile?.continuing || null"
        :continuing-progress="p.continuingProgress"
        :edu-records="p.eduRecords"
        :can-report="p.canReport"
        @update:active-metric="activeMetric = $event"
        @open-edu-add="p.openEduAdd"
        @open-edu-edit="p.openEduEdit"
        @remove-edu="p.removeEdu"
        @open-edu-files="p.openEduFiles"
      />

      <!-- 成长轨迹 -->
      <PortraitGrowth
        v-else-if="activeTab === 'track'"
        :track-events="p.profile?.timeline || []"
      />

      <!-- 课时汇总 -->
      <PortraitHours
        v-else-if="activeTab === 'hours'"
        :monthly-hours="p.monthlyHours"
        :monthly-importing="p.monthlyImporting"
        :can-import-hours="p.canImportHours"
        :template-url="monthlyHoursTemplateUrl"
        :file-input-ref="p.monthlyFileInput"
        @trigger-import="p.triggerMonthlyImport"
        @file-change="(input) => p.onMonthlyFileChange({ target: input })"
      />

      <!-- 能力画像 -->
      <PortraitAbility
        v-else-if="activeTab === 'portrait'"
        :dimensions="p.dimensions"
        :scores="p.scores"
        :has-score="p.hasScore"
        :ability-tags="p.abilityTags"
        @open-rule="p.ruleOpen = true"
      />

      <!-- 教科研成果 -->
      <PortraitAchievement
        v-else-if="activeTab === 'achievement'"
        :achievements="p.achievements"
        @open-files="p.openAchFiles"
      />

      <!-- 计划任务 -->
      <PortraitTask
        v-else-if="activeTab === 'plan'"
        :plan-tasks="p.planTasks"
        :can-edit-task="p.canEditTask"
        :task-form="p.taskForm"
        :task-saving="p.taskSaving"
        :editing-id="p.editingId"
        :edit-form="p.editForm"
        :edit-saving="p.editSaving"
        @add="p.handleAddTask"
        @start-edit="p.startEdit"
        @cancel-edit="p.cancelEdit"
        @save-edit="p.saveEdit"
        @delete="p.handleDeleteTask"
      />

      <!-- AI 智能点评 -->
      <PortraitAI
        v-else-if="activeTab === 'ai'"
        :chat-messages="p.chatMessages"
        :chat-input="p.chatInput"
        :chatting="p.chatting"
        :typing="p.typing"
        :chat-mode="p.chatMode"
        :quick-questions="p.quickQuestions"
        @update:chat-input="p.chatInput = $event"
        @ask="p.askAi"
        @reset="p.resetChat"
        @chat-box-ready="onChatBoxReady"
      />
    </template>

    <!-- 五维评分规则说明 -->
    <AppModal
      v-model:open="p.ruleOpen"
      title="五维评分规则"
      sub="各项满分 100 分，按培训学时、教科研成果、计划任务、学历职称等业务数据自动计算"
      width="620px"
    >
      <div class="flex flex-col gap-4">
        <div
          v-for="r in p.scoreRules"
          :key="r.dim"
          class="pb-3"
          style="border-bottom: 1px solid var(--rule-soft)"
        >
          <div class="flex items-center gap-2 mb-2">
            <AppTag
              type="navy"
              :text="r.dim"
            />
            <span class="hint">基础分 <span class="mono">{{ r.base }}</span> 分</span>
          </div>
          <div class="flex flex-col gap-1">
            <div
              v-for="(it, i) in r.items"
              :key="i"
              class="muted"
            >
              <span
                class="mono"
                style="color: var(--brass)"
              >·</span> {{ it }}
            </div>
          </div>
        </div>
      </div>
      <template #footer>
        <AppButton
          variant="outline"
          @click="p.ruleOpen = false"
        >
          关闭
        </AppButton>
      </template>
    </AppModal>

    <!-- 教科研成果 PDF 资料（只读） -->
    <AppModal
      v-model:open="p.achFileOpen"
      :title="p.achFileTitle"
      width="480px"
    >
      <LoadingBlock
        v-if="p.achFileLoading"
        :rows="3"
      />
      <EmptyState
        v-else-if="p.achFiles.length === 0"
        title="暂无资料"
      />
      <div
        v-else
        class="flex flex-col"
      >
        <div
          v-for="f in p.achFiles"
          :key="f.id"
          class="flex items-center justify-between py-2"
          style="border-bottom: 1px solid var(--rule-soft)"
        >
          <a
            :href="fileDownloadUrl(f.id)"
            target="_blank"
            class="link-btn"
          >{{ f.fileName }}</a>
          <span class="hint">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
        </div>
      </div>
      <template #footer>
        <AppButton
          variant="outline"
          @click="p.achFileOpen = false"
        >
          关闭
        </AppButton>
      </template>
    </AppModal>

    <!-- 继续教育上报 -->
    <AppModal
      v-model:open="p.eduModalOpen"
      :title="p.eduEditingId ? '编辑继续教育记录' : '上报继续教育记录'"
      sub="学习平台无法自动同步，请上传学习证明（PDF），提交后由人事管理员审核"
      width="580px"
    >
      <div class="flex flex-col gap-4">
        <div>
          <label class="field-label">学习内容 *</label>
          <input
            v-model="p.eduForm.content"
            class="input"
            placeholder="如：新时代教师专业发展专题培训"
          />
        </div>
        <div>
          <label class="field-label">平台/单位/机构 *</label>
          <input
            v-model="p.eduForm.platform"
            class="input"
            placeholder="如：国家中小学智慧教育平台"
          />
        </div>
        <div class="grid grid-cols-3 gap-4">
          <div>
            <label class="field-label">学时 *</label>
            <input
              v-model="p.eduForm.hours"
              type="number"
              min="0.5"
              step="0.5"
              class="input"
              placeholder="如 10"
            />
          </div>
          <div>
            <label class="field-label">专业/公共</label>
            <select
              v-model="p.eduForm.hourType"
              class="select"
            >
              <option
                v-for="t in p.eduHourTypes"
                :key="t"
              >
                {{ t }}
              </option>
            </select>
          </div>
          <div>
            <label class="field-label">线上/线下</label>
            <select
              v-model="p.eduForm.mode"
              class="select"
            >
              <option
                v-for="m in p.eduModes"
                :key="m"
              >
                {{ m }}
              </option>
            </select>
          </div>
        </div>
        <div>
          <label class="field-label">PDF 证明材料 {{ p.eduEditingId ? '（可追加）' : '*' }}</label>
          <div
            v-if="p.eduExistingFiles.length"
            class="flex flex-col mb-2"
          >
            <div
              v-for="f in p.eduExistingFiles"
              :key="f.id"
              class="flex items-center justify-between py-2"
              style="border-bottom: 1px solid var(--rule-soft)"
            >
              <a
                :href="eduFileDownloadUrl(f.id)"
                target="_blank"
                class="link-btn"
              >{{ f.fileName }}</a>
              <button
                class="link-btn link-btn--danger"
                @click="p.removeEduExistingFile(f)"
              >
                删除
              </button>
            </div>
          </div>
          <div
            v-if="p.eduNewFiles.length"
            class="flex flex-col mb-2"
          >
            <div
              v-for="(f, i) in p.eduNewFiles"
              :key="i"
              class="flex items-center justify-between py-2"
              style="border-bottom: 1px solid var(--rule-soft)"
            >
              <span>{{ f.name }}</span>
              <button
                class="link-btn link-btn--danger"
                @click="p.removeEduNewFile(i)"
              >
                移除
              </button>
            </div>
          </div>
          <input
            :ref="el => (p.eduFileInput = el)"
            type="file"
            accept="application/pdf"
            multiple
            class="hidden"
            @change="p.onEduFileChange"
          />
          <AppButton
            variant="outline"
            size="sm"
            @click="p.eduFileInput && p.eduFileInput.click()"
          >
            选择 PDF 资料
          </AppButton>
          <span class="hint ml-2">仅支持 PDF；审核通过后自动计入继续教育学时</span>
        </div>
      </div>
      <template #footer>
        <AppButton
          variant="outline"
          @click="p.eduModalOpen = false"
        >
          取消
        </AppButton>
        <AppButton
          :loading="p.eduSaving"
          @click="p.saveEdu"
        >
          提交
        </AppButton>
      </template>
    </AppModal>

    <!-- 继续教育资料查看 -->
    <AppModal
      v-model:open="p.eduFileOpen"
      :title="p.eduFileTitle"
      width="480px"
    >
      <LoadingBlock
        v-if="p.eduFileLoading"
        :rows="3"
      />
      <EmptyState
        v-else-if="p.eduFileList.length === 0"
        title="暂无资料"
      />
      <div
        v-else
        class="flex flex-col"
      >
        <div
          v-for="f in p.eduFileList"
          :key="f.id"
          class="flex items-center justify-between py-2"
          style="border-bottom: 1px solid var(--rule-soft)"
        >
          <a
            :href="eduFileDownloadUrl(f.id)"
            target="_blank"
            class="link-btn"
          >{{ f.fileName }}</a>
          <span class="hint">{{ (f.fileSize / 1024).toFixed(0) }} KB</span>
        </div>
      </div>
      <template #footer>
        <AppButton
          variant="outline"
          @click="p.eduFileOpen = false"
        >
          关闭
        </AppButton>
      </template>
    </AppModal>
  </div>
</template>

<style scoped>
/* 资料卡：深蓝横幅 + 白底信息区，颜色全部引用设计令牌 */
.portrait-banner {
    display: flex;
    align-items: center;
    gap: 20px;
    padding: 24px;
    background: linear-gradient(120deg, var(--navy) 0%, var(--navy-2) 100%);
    color: var(--surface);
}

.portrait-banner__avatar {
    width: 76px;
    height: 92px;
    display: grid;
    place-items: center;
    border: 1px dashed var(--navy-soft);
    background: var(--navy-2);
    font-size: 12px;
    color: var(--navy-soft);
    flex-shrink: 0;
}

.portrait-banner__main {
    flex: 1;
    min-width: 0;
}

.portrait-banner__name {
    font-family: var(--font-display);
    font-size: 26px;
    font-weight: 600;
    line-height: 1.3;
}

.portrait-banner__meta {
    display: flex;
    flex-wrap: wrap;
    gap: 18px;
    margin-top: 8px;
    font-size: 13px;
    color: var(--navy-soft);
}

.portrait-banner__badge {
    align-self: flex-start;
    padding: 1px 10px;
    border: 1px solid var(--navy-soft);
    border-radius: 999px;
    font-size: 11px;
    letter-spacing: .06em;
    color: var(--surface);
}
</style>
