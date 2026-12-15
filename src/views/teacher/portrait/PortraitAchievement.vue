<script setup>
// @author skye17
// 教科研成果页签：统计卡 + 成果清单 + PDF 查看（弹窗由父组件托管）
import { computed } from 'vue'
import AppTag from '@/components/ui/AppTag.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatCard from '@/components/ui/StatCard.vue'
import { auditType } from '@/utils/format'

defineOptions({ name: 'PortraitAchievement' })

const props = defineProps({
    achievements: { type: Array, default: () => [] }
})

defineEmits(['open-files'])

const achievementCounts = computed(() => ({
    total: props.achievements.length,
    audited: props.achievements.filter(a => a.status === '已审核').length,
    pending: props.achievements.filter(a => a.status === '待审核').length
}))
</script>

<template>
  <div class="flex flex-col gap-5">
    <div class="stat-grid">
      <StatCard
        label="成果总数"
        :value="achievementCounts.total"
        unit="项"
      />
      <StatCard
        label="已审核"
        :value="achievementCounts.audited"
        unit="项"
      />
      <StatCard
        label="待审核"
        :value="achievementCounts.pending"
        unit="项"
      />
    </div>

    <section class="card">
      <div class="card__body">
        <div class="sec-head">
          <span class="sec-no">01</span><span class="sec-head__text">成果清单</span>
        </div>
        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>类别</th>
                <th>分类</th>
                <th>成果名称</th>
                <th>获得时间</th>
                <th>资料</th>
                <th>状态</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="props.achievements.length === 0">
                <td colspan="6">
                  <EmptyState title="暂无教科研成果" />
                </td>
              </tr>
              <tr
                v-for="a in props.achievements"
                :key="a.id"
              >
                <td class="muted">
                  {{ a.category }}
                </td>
                <td>
                  <AppTag
                    type="navy"
                    :text="a.type"
                  />
                  <AppTag
                    v-if="a.subType"
                    type="muted"
                    :text="a.subType"
                    class="ml-1"
                  />
                </td>
                <td>
                  <div class="is-strong">
                    {{ a.title }}
                  </div>
                  <div
                    v-if="a.content"
                    class="hint mt-0.5"
                  >
                    {{ a.content }}
                  </div>
                </td>
                <td class="mono">
                  {{ a.achieveDate || '-' }}
                </td>
                <td>
                  <button
                    class="link-btn"
                    @click="$emit('open-files', a)"
                  >
                    {{ a.fileCount ?? 0 }} 份
                  </button>
                </td>
                <td>
                  <AppTag
                    :type="auditType(a.status)"
                    :text="a.status"
                  />
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>
  </div>
</template>
