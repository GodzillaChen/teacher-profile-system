<script setup>
// @author skye17
// 批量导入教师信息弹窗（对应原 HTML #importModal）
// 显隐由 store.showImportModal 控制；模板下载 + Excel 上传 + 导入结果明细
import { ref } from 'vue'
import { store } from '../store.js'
import { importTeachers, teacherTemplateUrl } from '../api/teacher.js'

const file = ref(null)
const importing = ref(false)
const result = ref(null) // { successCount, skipCount, errorCount, skipped[], errors[] }

// 关闭弹窗并重置状态
function close() {
    store.showImportModal = false
    file.value = null
    result.value = null
}

// 选择文件（重新选择时清空上一次导入结果）
function onFileChange(e) {
    file.value = e.target.files && e.target.files[0] ? e.target.files[0] : null
    result.value = null
}

async function startImport() {
    if (!file.value) {
        alert('请先选择要导入的 Excel 文件')
        return
    }
    importing.value = true
    try {
        const fd = new FormData()
        fd.append('file', file.value)
        result.value = await importTeachers(fd)
        // 通知教师列表刷新（TeacherInfoManage 监听该版本号）
        store.teacherListVersion++
        const r = result.value
        alert(`导入完成：成功 ${r.successCount} 条，跳过 ${r.skipCount} 条，失败 ${r.errorCount} 条`)
    } catch (e) {
        alert(e.message)
    } finally {
        importing.value = false
    }
}
</script>

<template>
    <!-- Transition name="modal"：遮罩淡入淡出；面板 class="modal-panel" 负责缩放弹出/收回动画 -->
    <Transition name="modal">
        <div v-if="store.showImportModal" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[520px] p-6">
                <div class="text-lg font-bold text-primary mb-4">批量导入教师信息</div>
                <div class="space-y-4">
                    <div class="bg-bg-page p-4 rounded-md">
                        <div class="text-sm text-gray-600 mb-2">操作说明：</div>
                        <ol class="text-xs text-gray-500 space-y-1 list-decimal pl-4">
                            <li>先下载导入模板，按模板格式填写教师信息</li>
                            <li>工号、姓名为必填项；工号已存在时会自动跳过</li>
                            <li>日期格式为 YYYY-MM-DD，年龄/教龄请填写数字</li>
                            <li>支持 .xlsx/.xls 格式文件，导入结果会逐行提示</li>
                        </ol>
                    </div>
                    <a :href="teacherTemplateUrl()" class="btn-outline text-sm inline-block" target="_blank">
                        📥 下载导入模板
                    </a>
                    <div>
                        <label class="form-label">上传文件</label>
                        <label class="block border-2 border-dashed border-border-light rounded-md p-8 text-center hover:border-primary transition-colors cursor-pointer">
                            <input type="file" accept=".xlsx,.xls" class="hidden" @change="onFileChange">
                            <div class="text-gray-400 mb-2">点击选择 Excel 文件</div>
                            <div class="text-xs text-gray-400">
                                {{ file ? file.name : '支持 .xlsx/.xls 格式' }}
                            </div>
                        </label>
                    </div>

                    <!-- 导入结果：成功/跳过/失败数量 + 失败与跳过明细 -->
                    <div v-if="result" class="bg-bg-page p-4 rounded-md text-sm space-y-2 max-h-48 overflow-y-auto">
                        <div class="text-gray-700">
                            成功 <span class="text-success font-medium">{{ result.successCount }}</span> 条 ·
                            跳过 <span class="text-accent font-medium">{{ result.skipCount }}</span> 条 ·
                            失败 <span class="text-danger font-medium">{{ result.errorCount }}</span> 条
                        </div>
                        <div v-for="item in result.errors" :key="'e' + item.row" class="text-xs text-danger">
                            第 {{ item.row }} 行：{{ item.message }}
                        </div>
                        <div v-for="item in result.skipped" :key="'s' + item.row" class="text-xs text-gray-500">
                            第 {{ item.row }} 行：{{ item.empNo ? item.empNo + ' ' : '' }}{{ item.message }}
                        </div>
                    </div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" :disabled="importing" @click="close">关闭</button>
                    <button class="btn-primary" :disabled="importing || !file" @click="startImport">
                        {{ importing ? '导入中...' : '开始导入' }}
                    </button>
                </div>
            </div>
        </div>
    </Transition>
</template>
