<script setup>
// @author skye17
// 教师端 - 教科研：个人成果填报
// 分类体系（与后端 t_achievement 一致）：
//   大类 category：教学成果 / 科研成果 / 教研成果（页签切换）
//   分类 type：课题 / 论文 / 专利 / 竞赛 / 精品课 / 其他
//   细分 subType：课题 → 校级/区级/市级/省级/国家级课题；竞赛 → 个人竞赛/带学生竞赛；其余无细分
// 状态：待审核（可编辑/删除）→ 已审核（锁定只读，由校级/部门管理者审核）
import { computed, onMounted, reactive, ref } from 'vue'
import { store } from '../store.js'
import { listMyAchievements, addAchievement, updateAchievement, deleteAchievement, addFiles, deleteFile, listFiles, fileDownloadUrl } from '../api/achievement.js'

// ---------- 分类体系（纯前端配置，后端同步校验） ----------
const categories = ['教学成果', '科研成果', '教研成果']
const typeOptions = ['课题', '论文', '专利', '竞赛', '精品课', '其他']
const topicSubTypes = ['校级课题', '区级课题', '市级课题', '省级课题', '国家级课题']
const compSubTypes = ['个人竞赛', '带学生竞赛']

const ownEmpNo = computed(() => store.currentUser?.empNo || '')
const activeCategory = ref('教学成果') // 当前页签（大类）
const list = ref([])                    // 本人全部成果
const loading = ref(false)

// 按当前页签过滤 + 统计
const rows = computed(() => list.value.filter(a => a.category === activeCategory.value))
const pendingCount = computed(() => rows.value.filter(a => a.status === '待审核').length)

// ---------- 弹窗表单（新增/编辑/查看三种模式共用） ----------
const modalOpen = ref(false)
const modalMode = ref('add') // add 新增 / edit 编辑 / view 查看（只读）
const editingId = ref(null)  // 编辑/查看的成果主键
const form = reactive({ type: '', subType: '', title: '', achieveDate: '', content: '' })
const saving = ref(false)

// ---------- PDF 资料（新增时必填≥1份；编辑时可追加/删除，查看时只读） ----------
const existingFiles = ref([])   // 已有附件（后端返回：{id,fileName,fileSize,...}）
const newFiles = ref([])        // 本次新选择待上传的 File 对象
const fileInput = ref(null)     // 隐藏的 <input type=file> 引用，用于触发选择

// 细分下拉的选项：课题 → 课题级别；竞赛 → 竞赛类型；其余分类不显示
const subTypeOptions = computed(() => form.type === '课题' ? topicSubTypes : compSubTypes)
const needSubType = computed(() => form.type === '课题' || form.type === '竞赛')
const isView = computed(() => modalMode.value === 'view')

// 拉取本人成果列表
async function load() {
    if (!ownEmpNo.value) return
    loading.value = true
    try {
        list.value = await listMyAchievements(ownEmpNo.value, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    } finally {
        loading.value = false
    }
}
onMounted(load)

// 切换页签时不用重新请求（一次全量拉到本地过滤）
function switchCategory(c) {
    activeCategory.value = c
}

// 打开新增弹窗：表单重置，分类默认未选（强制选择）
function openAdd() {
    modalMode.value = 'add'
    editingId.value = null
    form.type = ''
    form.subType = ''
    form.title = ''
    form.achieveDate = ''
    form.content = ''
    existingFiles.value = []
    newFiles.value = []
    modalOpen.value = true
}

// 打开编辑/查看弹窗：回填该条数据，并拉取已有附件
async function openForm(mode, a) {
    modalMode.value = mode
    editingId.value = a.id
    form.type = a.type
    form.subType = a.subType || ''
    form.title = a.title
    form.achieveDate = a.achieveDate || ''
    form.content = a.content || ''
    newFiles.value = []
    existingFiles.value = []
    modalOpen.value = true
    if (a.id) {
        try {
            existingFiles.value = await listFiles(a.id, store.currentUser?.userId)
        } catch (e) {
            existingFiles.value = [] // 附件加载失败不阻塞编辑
        }
    }
}

// 分类变化时细分联动：切到非课题/竞赛分类清空细分
function onTypeChange() {
    if (!needSubType.value) form.subType = ''
}

// 选择文件：只接受 PDF，其余提示并跳过
function onFileChange(e) {
    const picked = Array.from(e.target.files || [])
    for (const f of picked) {
        if (!f.name.toLowerCase().endsWith('.pdf')) {
            alert(`「${f.name}」不是 PDF 文件，仅支持 PDF 格式`)
            continue
        }
        newFiles.value.push(f)
    }
    e.target.value = '' // 清空，允许再次选择同一文件
}

// 移除本次新选的某个文件
function removeNewFile(i) {
    newFiles.value.splice(i, 1)
}

// 删除已有附件（仅编辑中的待审核成果可删，至少保留一份由后端兜底校验）
async function removeExistingFile(f) {
    if (!confirm(`确定删除资料「${f.fileName}」吗？`)) return
    try {
        await deleteFile(editingId.value, f.id, ownEmpNo.value)
        existingFiles.value = await listFiles(editingId.value, store.currentUser?.userId)
    } catch (e) {
        alert(e.message)
    }
}

// 保存（新增/编辑共用）：校验 → 提交（新增带 PDF，编辑可追加 PDF）→ 刷新列表并关闭
async function save() {
    if (!form.type) { alert('请选择成果分类'); return }
    if (needSubType.value && !form.subType) { alert(form.type === '课题' ? '请选择课题级别' : '请选择竞赛类型'); return }
    if (!form.title.trim()) { alert('请填写成果名称'); return }
    if (modalMode.value === 'add' && newFiles.value.length === 0) { alert('请上传至少一份 PDF 资料'); return }
    saving.value = true
    try {
        if (modalMode.value === 'add') {
            // 新增：multipart 一次性提交字段 + 多份 PDF
            const fd = new FormData()
            fd.append('empNo', ownEmpNo.value)
            fd.append('category', activeCategory.value)
            fd.append('type', form.type)
            fd.append('subType', needSubType.value ? form.subType : '')
            fd.append('title', form.title.trim())
            fd.append('achieveDate', form.achieveDate)
            fd.append('content', form.content.trim())
            newFiles.value.forEach(f => fd.append('files', f))
            await addAchievement(fd)
        } else {
            // 编辑：先改文字字段，再追加新选择的 PDF（若有）
            await updateAchievement(editingId.value, {
                empNo: ownEmpNo.value,
                category: activeCategory.value,
                type: form.type,
                subType: needSubType.value ? form.subType : '',
                title: form.title.trim(),
                achieveDate: form.achieveDate,
                content: form.content.trim()
            })
            if (newFiles.value.length > 0) {
                const fd = new FormData()
                newFiles.value.forEach(f => fd.append('files', f))
                await addFiles(editingId.value, ownEmpNo.value, fd)
            }
        }
        modalOpen.value = false
        await load()
    } catch (e) {
        alert(e.message) // 后端提示：已审核不可修改 / 仅支持 PDF / 分类非法 等
    } finally {
        saving.value = false
    }
}

// 删除（仅待审核）：确认 → 调后端 → 刷新
async function remove(a) {
    if (!confirm(`确定删除成果「${a.title}」吗？`)) return
    try {
        await deleteAchievement(a.id, ownEmpNo.value)
        await load()
    } catch (e) {
        alert(e.message)
    }
}

// 状态标签配色：待审核=橙黄、已审核=绿、已驳回=红
function statusClass(status) {
    if (status === '已审核') return 'bg-success/10 text-success'
    if (status === '已驳回') return 'bg-danger/10 text-danger'
    return 'bg-accent/10 text-accent'
}

// CSV 单元格转义（含逗号/引号/换行时加引号）
function csvCell(v) {
    v = v ?? ''
    v = String(v)
    return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v
}

// 导出 CSV：导出当前页签下的全部成果，UTF-8 带 BOM 防 Excel 乱码
function download() {
    const list = rows.value
    if (!list.length) { alert('暂无可导出的数据'); return }
    const header = ['类别', '分类', '细分', '成果名称', '内容', '获得时间', '状态', '资料数']
    const lines = [header.map(csvCell).join(',')]
    for (const a of list) {
        lines.push([
            a.category, a.type, a.subType || '', a.title, a.content || '',
            a.achieveDate || '', a.status, a.fileCount ?? 0
        ].map(csvCell).join(','))
    }
    const blob = new Blob(['\ufeff' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' })
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = activeCategory.value + '成果.csv'
    a.click()
    URL.revokeObjectURL(a.href)
}
</script>

<template>
    <div class="mb-5">
        <h2 class="text-xl font-bold text-primary">教科研</h2>
        <p class="text-gray-500 text-sm mt-1">填报个人成果数据，提交后由管理者审核</p>
    </div>

    <div class="card">
        <!-- 三大类页签：教学成果 / 科研成果 / 教研成果 -->
        <div class="flex border-b border-border-light mb-4">
            <div v-for="c in categories" :key="c" class="px-4 py-2 text-sm cursor-pointer transition-colors"
                :class="activeCategory === c
                    ? 'border-b-2 border-primary text-primary font-medium'
                    : 'text-gray-500 hover:text-accent border-b-2 border-transparent'"
                @click="switchCategory(c)">
                {{ c }}
            </div>
        </div>

        <!-- 工具栏：统计 + 新增按钮 -->
        <div class="flex justify-between items-center mb-4">
            <div class="text-sm text-gray-600">共 {{ rows.length }} 条记录，待审核 {{ pendingCount }} 条</div>
            <div class="flex gap-2">
                <button class="btn-outline text-sm" :disabled="loading" @click="download">⬇ 导出</button>
                <button class="btn-primary text-sm" @click="openAdd">+ 新增成果</button>
            </div>
        </div>

        <!-- 成果列表 -->
        <table class="w-full">
            <thead>
                <tr>
                    <th class="table-th">成果名称</th>
                    <th class="table-th">分类</th>
                    <th class="table-th">获得时间</th>
                    <th class="table-th">资料</th>
                    <th class="table-th">状态</th>
                    <th class="table-th">操作</th>
                </tr>
            </thead>
            <tbody>
                <tr v-if="rows.length === 0">
                    <td colspan="6" class="table-td text-center text-gray-400 py-8">
                        {{ loading ? '加载中...' : '暂无成果记录，点击右上角「+ 新增成果」开始填报' }}
                    </td>
                </tr>
                <tr v-for="(a, idx) in rows" :key="a.id" class="table-row animate-row"
                    :style="{ animationDelay: (idx * 30) + 'ms' }">
                    <td class="table-td">
                        <div class="font-medium">{{ a.title }}</div>
                        <div v-if="a.content" class="text-xs text-gray-400 mt-0.5 truncate max-w-80">{{ a.content }}</div>
                    </td>
                    <td class="table-td">
                        <span class="tag bg-primary/10 text-primary">{{ a.type }}</span>
                        <span v-if="a.subType" class="tag bg-gray-100 text-gray-500 ml-1">{{ a.subType }}</span>
                    </td>
                    <td class="table-td text-gray-500">{{ a.achieveDate || '-' }}</td>
                    <td class="table-td">
                        <span class="text-gray-600 text-sm">{{ a.fileCount ?? 0 }} 份</span>
                    </td>
                    <td class="table-td">
                        <span class="tag" :class="statusClass(a.status)">{{ a.status }}</span>
                        <div v-if="a.status === '已驳回' && a.auditRemark" class="text-xs text-danger mt-1 max-w-60">
                            驳回原因：{{ a.auditRemark }}
                        </div>
                    </td>
                    <td class="table-td">
                        <!-- 待审核 / 已驳回：可编辑/删除（驳回后修改会重新提交）；已审核：只读查看 -->
                        <template v-if="a.status === '待审核' || a.status === '已驳回'">
                            <span class="text-primary text-sm cursor-pointer hover:opacity-70" @click="openForm('edit', a)">编辑</span>
                            <span class="text-danger text-sm cursor-pointer hover:opacity-70 ml-3" @click="remove(a)">删除</span>
                        </template>
                        <span v-else class="text-primary text-sm cursor-pointer hover:opacity-70" @click="openForm('view', a)">查看</span>
                    </td>
                </tr>
            </tbody>
        </table>
    </div>

    <!-- 新增/编辑/查看弹窗（三种模式共用，view 时只读） -->
    <Transition name="modal">
        <div v-if="modalOpen" class="fixed inset-0 bg-black/30 flex items-center justify-center z-50">
            <div class="modal-panel bg-white rounded-lg w-[520px] p-6">
                <div class="text-lg font-bold text-primary mb-4">
                    {{ modalMode === 'add' ? '新增成果' : modalMode === 'edit' ? '编辑成果' : '成果详情' }}
                    <span class="text-sm font-normal text-gray-400 ml-2">{{ activeCategory }}</span>
                </div>
                <div class="space-y-4">
                    <div class="grid grid-cols-2 gap-4">
                        <div>
                            <label class="block text-sm text-gray-600 mb-1">分类 *</label>
                            <select v-model="form.type" :disabled="isView" @change="onTypeChange"
                                class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary text-sm disabled:bg-bg-page disabled:text-gray-500">
                                <option value="" disabled>请选择分类</option>
                                <option v-for="t in typeOptions" :key="t" :value="t">{{ t }}</option>
                            </select>
                        </div>
                        <div v-if="needSubType">
                            <label class="block text-sm text-gray-600 mb-1">{{ form.type === '课题' ? '课题级别' : '竞赛类型' }} *</label>
                            <select v-model="form.subType" :disabled="isView"
                                class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary text-sm disabled:bg-bg-page disabled:text-gray-500">
                                <option value="" disabled>请选择</option>
                                <option v-for="s in subTypeOptions" :key="s" :value="s">{{ s }}</option>
                            </select>
                        </div>
                    </div>
                    <div>
                        <label class="block text-sm text-gray-600 mb-1">成果名称 *</label>
                        <input v-model="form.title" :disabled="isView" placeholder="请输入成果名称"
                            class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary text-sm disabled:bg-bg-page disabled:text-gray-500">
                    </div>
                    <div>
                        <label class="block text-sm text-gray-600 mb-1">获得时间</label>
                        <input v-model="form.achieveDate" type="month" :disabled="isView"
                            class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary text-sm disabled:bg-bg-page disabled:text-gray-500">
                    </div>
                    <div>
                        <label class="block text-sm text-gray-600 mb-1">成果内容（选填）</label>
                        <textarea v-model="form.content" :disabled="isView" rows="3" placeholder="简要描述成果情况"
                            class="w-full px-3 py-2 border border-border-light rounded-md focus:outline-none focus:border-primary text-sm resize-none disabled:bg-bg-page disabled:text-gray-500"></textarea>
                    </div>
                    <div>
                        <label class="block text-sm text-gray-600 mb-1">
                            成果资料（PDF）<span class="text-gray-400">至少一份</span>
                        </label>
                        <!-- 已有附件（编辑/查看时） -->
                        <div v-if="existingFiles.length" class="mb-2 space-y-1">
                            <div v-for="f in existingFiles" :key="f.id"
                                class="flex items-center justify-between bg-bg-page px-3 py-1.5 rounded text-sm">
                                <a :href="fileDownloadUrl(f.id, store.currentUser?.userId)" target="_blank"
                                    class="text-primary hover:underline truncate flex-1">📄 {{ f.fileName }}</a>
                                <span v-if="!isView" class="text-danger text-xs cursor-pointer hover:opacity-70 ml-2 shrink-0"
                                    @click="removeExistingFile(f)">删除</span>
                            </div>
                        </div>
                        <!-- 本次新选的待上传文件 -->
                        <div v-if="newFiles.length" class="mb-2 space-y-1">
                            <div v-for="(f, i) in newFiles" :key="i"
                                class="flex items-center justify-between bg-bg-page px-3 py-1.5 rounded text-sm">
                                <span class="truncate flex-1 text-gray-700">📄 {{ f.name }}</span>
                                <span class="text-danger text-xs cursor-pointer hover:opacity-70 ml-2 shrink-0"
                                    @click="removeNewFile(i)">移除</span>
                            </div>
                        </div>
                        <!-- 上传入口（新增/编辑可操作，查看只读） -->
                        <template v-if="!isView">
                            <input ref="fileInput" type="file" accept="application/pdf" multiple class="hidden"
                                @change="onFileChange">
                            <button type="button" class="btn-outline text-sm !py-1.5" @click="fileInput.click()">+ 选择 PDF 资料</button>
                            <span class="text-xs text-gray-400 ml-2">仅支持 PDF，可多选</span>
                        </template>
                        <div v-else-if="!existingFiles.length" class="text-xs text-gray-400">暂无资料</div>
                    </div>
                </div>
                <div class="flex justify-end gap-3 mt-6">
                    <button class="btn-outline" @click="modalOpen = false">{{ isView ? '关闭' : '取消' }}</button>
                    <button v-if="!isView" class="btn-primary" :disabled="saving" @click="save">
                        {{ saving ? '保存中...' : '保存' }}
                    </button>
                </div>
            </div>
        </div>
    </Transition>
</template>
