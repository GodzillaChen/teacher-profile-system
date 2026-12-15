<script setup>
// @author skye17
// 计划任务页签：新增 / 编辑 / 删除 / 状态更新
// CRUD handler 由父组件 composable 提供，这里只负责模板绑定
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'

defineOptions({ name: 'PortraitTask' })

const props = defineProps({
    planTasks: { type: Array, default: () => [] },
    canEditTask: { type: Boolean, default: false },
    taskForm: { type: Object, default: () => ({ title: '', deadline: '', status: '未开始' }) },
    taskSaving: { type: Boolean, default: false },
    editingId: { type: Number, default: null },
    editForm: { type: Object, default: () => ({ title: '', deadline: '', status: '未开始' }) },
    editSaving: { type: Boolean, default: false }
})

defineEmits(['add', 'start-edit', 'cancel-edit', 'save-edit', 'delete'])

function statusType(status) {
    if (status === '已完成') return 'ok'
    if (status === '进行中') return 'navy'
    return 'muted'
}
</script>

<template>
  <section class="card">
    <div class="card__body">
      <div class="sec-head">
        <span class="sec-no">01</span><span class="sec-head__text">计划任务</span>
      </div>

      <div
        v-if="props.canEditTask"
        class="filter mb-4"
        style="border: 1px solid var(--rule-soft)"
      >
        <div
          class="filter__field"
          style="flex: 1; min-width: 200px"
        >
          <label
            class="field-label"
            for="task-title"
            style="margin: 0"
          >任务名称</label>
          <input
            id="task-title"
            v-model="props.taskForm.title"
            class="input"
            style="width: 100%"
            placeholder="如：参加教学能力大赛"
          />
        </div>
        <div class="filter__field">
          <label
            class="field-label"
            for="task-deadline"
            style="margin: 0"
          >计划完成时间</label>
          <input
            id="task-deadline"
            v-model="props.taskForm.deadline"
            type="date"
            class="input"
          />
        </div>
        <div class="filter__field">
          <label
            class="field-label"
            for="task-status"
            style="margin: 0"
          >状态</label>
          <select
            id="task-status"
            v-model="props.taskForm.status"
            class="select"
          >
            <option>未开始</option>
            <option>进行中</option>
            <option>已完成</option>
          </select>
        </div>
        <AppButton
          size="sm"
          :loading="props.taskSaving"
          @click="$emit('add')"
        >
          新增任务
        </AppButton>
      </div>

      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>任务名称</th>
              <th>计划完成时间</th>
              <th>状态</th>
              <th v-if="props.canEditTask">
                操作
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="props.planTasks.length === 0">
              <td :colspan="props.canEditTask ? 4 : 3">
                <EmptyState
                  title="暂无任务"
                  :hint="props.canEditTask ? '可在上方新增年度继续教育任务。' : ''"
                />
              </td>
            </tr>
            <tr
              v-for="t in props.planTasks"
              :key="t.id"
            >
              <template v-if="props.canEditTask && props.editingId === t.id">
                <td>
                  <input
                    v-model="props.editForm.title"
                    class="input"
                  />
                </td>
                <td>
                  <input
                    v-model="props.editForm.deadline"
                    type="date"
                    class="input"
                  />
                </td>
                <td>
                  <select
                    v-model="props.editForm.status"
                    class="select"
                  >
                    <option>未开始</option>
                    <option>进行中</option>
                    <option>已完成</option>
                  </select>
                </td>
                <td>
                  <div class="row-actions">
                    <button
                      class="link-btn"
                      :disabled="props.editSaving"
                      @click="$emit('save-edit', t)"
                    >
                      保存
                    </button>
                    <button
                      class="link-btn"
                      @click="$emit('cancel-edit')"
                    >
                      取消
                    </button>
                  </div>
                </td>
              </template>
              <template v-else>
                <td class="is-strong">
                  {{ t.title }}
                </td>
                <td class="mono">
                  {{ t.deadline }}
                </td>
                <td>
                  <AppTag
                    :type="statusType(t.status)"
                    :text="t.status"
                  />
                </td>
                <td v-if="props.canEditTask">
                  <div class="row-actions">
                    <button
                      class="link-btn"
                      @click="$emit('start-edit', t)"
                    >
                      编辑
                    </button>
                    <button
                      class="link-btn link-btn--danger"
                      @click="$emit('delete', t)"
                    >
                      删除
                    </button>
                  </div>
                </td>
              </template>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </section>
</template>
