<script setup>
// @author skye17
// 人事管理员 - 审核中心（单级审核：教师提交 → 人事终审）
// 教科研与继续教育集中在一页处理；数据范围全校，按部门筛选便于批量核对
defineOptions({ name: 'HrAudit' })

import { computed, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppTabs from '@/components/ui/AppTabs.vue'
import AchievementAudit from '@/components/domain/AchievementAudit.vue'
import EduRecordAudit from '@/components/domain/EduRecordAudit.vue'

const tabs = [
    { key: 'achievement', name: '教科研审核' },
    { key: 'edu', name: '继续教育审核' }
]

const active = ref(tabs[0].key)
const current = computed(() => tabs.find(t => t.key === active.value) || tabs[0])
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="审核中心"
      sub="集中处理全校教师提交的审核事项，通过后即时计入教师评价与学时统计"
    >
      <template #actions>
        <span class="hint">角色：人事管理员</span>
      </template>
    </PageHeader>

    <div class="sec-head">
      <span class="sec-no">01</span>
      <span class="sec-head__text">待办审核事项</span>
    </div>
    <AppTabs
      v-model="active"
      :items="tabs"
    />

    <AchievementAudit
      v-if="current.key === 'achievement'"
      embedded
    />
    <EduRecordAudit
      v-else
      embedded
    />
  </div>
</template>
