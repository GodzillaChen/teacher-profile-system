<script setup>
// @author skye17
// 画像弹窗：管理端抽查 / 档案查看时，在不跳页的情况下展开某位教师的完整画像
import AppModal from '@/components/ui/AppModal.vue'
import TPortrait from '@/views/teacher/TPortrait.vue'

defineProps({ empNo: { type: String, default: '' } })
const open = defineModel('open', { type: Boolean, default: false })
</script>

<template>
  <AppModal
    v-model:open="open"
    title="教师画像"
    sub="档案、培训、学时与能力评价的完整视图"
    width="1180px"
  >
    <TPortrait
      v-if="open && empNo"
      :emp-no="empNo"
      embedded
    />
  </AppModal>
</template>
