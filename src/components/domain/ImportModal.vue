<script setup>
// @author skye17
// 教师档案批量导入：模板下载 → 上传 Excel → 逐行结果反馈
import { ref, watch } from 'vue'
import AppModal from '@/components/ui/AppModal.vue'
import AppButton from '@/components/ui/AppButton.vue'
import { importTeachers, teacherTemplateUrl } from '@/api/teacher'
import { useUiStore } from '@/stores/ui'

const props = defineProps({ open: Boolean })
const emit = defineEmits(['update:open', 'imported'])

const ui = useUiStore()
const file = ref(null)
const importing = ref(false)
const result = ref(null)
const input = ref(null)

watch(() => props.open, open => {
    if (!open) return
    file.value = null
    result.value = null
    // 清空 input 的 value，关闭后再次选择同一个文件也能触发 change
    if (input.value) input.value.value = ''
})

function close() {
    emit('update:open', false)
}

function onFile(e) {
    file.value = e.target.files?.[0] || null
    result.value = null
    // 读取后立即清空，允许再次选择同一个文件
    e.target.value = ''
}

async function start() {
    if (!file.value) {
        ui.warn('请先选择 Excel 文件')
        return
    }
    importing.value = true
    try {
        const fd = new FormData()
        fd.append('file', file.value)
        result.value = await importTeachers(fd)
        emit('imported')
        ui.success(`导入完成：成功 ${result.value.successCount} 条`)
    } catch (e) {
        ui.error(e.message)
    } finally {
        importing.value = false
    }
}
</script>

<template>
  <AppModal
    :open="open"
    title="批量导入教师档案"
    sub="按模板填写后上传，工号重复的记录会自动跳过"
    width="540px"
    @update:open="close"
  >
    <div class="space-y-4">
      <div class="note">
        <div>
          <div class="note__title">
            填写说明
          </div>
          <ol
            class="mt-1 space-y-1"
            style="padding-left: 18px; list-style: decimal"
          >
            <li>先下载模板，按列填写教师信息，不要改动表头</li>
            <li>工号、姓名为必填；工号已存在时自动跳过</li>
            <li>日期格式 YYYY-MM-DD，年龄与教龄填数字</li>
            <li>支持 .xlsx / .xls，导入后会逐行提示问题</li>
          </ol>
        </div>
      </div>

      <a
        :href="teacherTemplateUrl()"
        target="_blank"
        class="link-btn"
      >下载导入模板</a>

      <label
        class="block cursor-pointer"
        style="border: 1px dashed var(--rule-strong); border-radius: var(--radius); padding: 26px 16px; text-align: center"
      >
        <input
          ref="input"
          type="file"
          accept=".xlsx,.xls"
          class="hidden"
          @change="onFile"
        >
        <div style="color: var(--ink-3); font-size: var(--text-sm)">
          {{ file ? file.name : '点击选择 Excel 文件' }}
        </div>
        <div class="hint mt-1">支持 .xlsx / .xls</div>
      </label>

      <div
        v-if="result"
        class="space-y-2"
        style="max-height: 180px; overflow-y: auto"
      >
        <div class="text-sm">
          成功 <span
            class="mono"
            style="color: var(--ok)"
          >{{ result.successCount }}</span> 条 ·
          跳过 <span
            class="mono"
            style="color: var(--warn)"
          >{{ result.skipCount }}</span> 条 ·
          失败 <span
            class="mono"
            style="color: var(--danger)"
          >{{ result.errorCount }}</span> 条
        </div>
        <div
          v-for="item in result.errors"
          :key="'e' + item.row"
          class="hint"
          style="color: var(--danger)"
        >
          第 {{ item.row }} 行：{{ item.message }}
        </div>
        <div
          v-for="item in result.skipped"
          :key="'s' + item.row"
          class="hint"
        >
          第 {{ item.row }} 行：{{ item.empNo ? item.empNo + ' ' : '' }}{{ item.message }}
        </div>
      </div>
    </div>

    <template #footer>
      <AppButton
        variant="outline"
        :disabled="importing"
        @click="close"
      >
        关闭
      </AppButton>
      <AppButton
        :loading="importing"
        :disabled="!file"
        @click="start"
      >
        开始导入
      </AppButton>
    </template>
  </AppModal>
</template>
