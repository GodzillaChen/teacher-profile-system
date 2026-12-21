<script setup>
// @author skye17
// 部门管理端 - 审核中心
// 页签切换两类审核事项，均只处理本部门教师提交的数据
defineOptions({ name: 'DeptAudit' })

import { ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppTabs from '@/components/ui/AppTabs.vue'
import AchievementAudit from '@/components/domain/AchievementAudit.vue'
import EduRecordAudit from '@/components/domain/EduRecordAudit.vue'

const tabs = [
    { key: 'achievement', name: '教科研审核' },
    { key: 'edu', name: '继续教育审核' }
]
const active = ref('achievement')
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="审核中心"
      sub="处理本部门教师提交的审核事项。通过后成果与学时即时计入教师画像与统计。"
    />

    <AppTabs
      v-model="active"
      :items="tabs"
    />

    <AchievementAudit
      v-if="active === 'achievement'"
      role="dept"
      embedded
    />
    <EduRecordAudit
      v-else
      role="dept"
      embedded
    />
  </div>
</template>
