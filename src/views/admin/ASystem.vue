<script setup>
// @author skye17
// 校级管理端 - 系统管理（教师信息 / 账号与权限 / 部门管理三个页签）
// 四级权限规则：校级 → 人事管理员 → 部门管理者 → 青年教师；校级账号不可在此修改（接口同样拦截）
import { computed, reactive, ref, watch } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import AppTabs from '@/components/ui/AppTabs.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppTag from '@/components/ui/AppTag.vue'
import AppModal from '@/components/ui/AppModal.vue'
import Pagination from '@/components/ui/Pagination.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import AddUserModal from '@/components/domain/AddUserModal.vue'
import Directory from '@/views/shared/Directory.vue'
import { listUsers, updateUserRole, updateUserStatus } from '@/api/user.js'
import { addDept, deleteDept, listDeptNames, listDepts, renameDept, setDeptManager } from '@/api/dept.js'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { roleName } from '@/utils/format'

defineOptions({ name: 'AdminSystem' })

const auth = useAuthStore()
const ui = useUiStore()

const tabs = [
    { key: 'teacher', name: '教师信息管理' },
    { key: 'account', name: '账号与权限' },
    { key: 'dept', name: '部门管理' }
]
const active = ref('teacher')

const operatorId = computed(() => auth.user?.userId || '')

// ============ 账号与权限 ============
const userList = ref([])
const userLoading = ref(false)
const userSaving = ref('')
const usersLoaded = ref(false)
const addUserOpen = ref(false)

const draft = reactive({ keyword: '', role: '', dept: '' })
const applied = reactive({ keyword: '', role: '', dept: '' })
const pageNum = ref(1)
const pageSize = 10

const adminCount = computed(() => userList.value.filter(u => u.role === 'admin').length)
const deptCount = computed(() => userList.value.filter(u => u.role === 'dept').length)
const hrCount = computed(() => userList.value.filter(u => u.role === 'hr').length)
const teacherCount = computed(() => userList.value.filter(u => u.role === 'teacher').length)

// 按已生效的条件过滤；工号/姓名统一转小写做不区分大小写的匹配
const filtered = computed(() => {
    const kw = applied.keyword.trim().toLowerCase()
    return userList.value.filter(u => {
        const hitKeyword = !kw ||
            (u.userId || '').toLowerCase().includes(kw) ||
            (u.name || '').toLowerCase().includes(kw)
        const hitRole = !applied.role || u.role === applied.role
        const hitDept = !applied.dept || u.dept === applied.dept
        return hitKeyword && hitRole && hitDept
    })
})

const pages = computed(() => Math.max(1, Math.ceil(filtered.value.length / pageSize)))
const pageRows = computed(() => filtered.value.slice((pageNum.value - 1) * pageSize, pageNum.value * pageSize))

// 条件变化后若当前页越界（如只剩 1 页），自动回退到最后一页
watch(filtered, () => {
    if (pageNum.value > pages.value) pageNum.value = pages.value
})

async function loadUsers() {
    userLoading.value = true
    try {
        userList.value = await listUsers()
        usersLoaded.value = true
        pageNum.value = 1
    } catch (e) {
        ui.error(e.message)
    } finally {
        userLoading.value = false
    }
}

function searchUsers() {
    Object.assign(applied, { keyword: draft.keyword, role: draft.role, dept: draft.dept })
    pageNum.value = 1
}

function resetUsers() {
    Object.assign(draft, { keyword: '', role: '', dept: '' })
    Object.assign(applied, { keyword: '', role: '', dept: '' })
    pageNum.value = 1
}

function goPage(p) {
    pageNum.value = p
}

// 修改角色：下拉变更 → 确认 → 调后端 → 刷新列表
async function changeRole(u, event) {
    const role = event.target.value
    if (u.role === role) return
    const ok = await ui.confirm({
        title: '修改角色权限',
        description: `确定将「${u.name}（${u.userId}）」的角色由「${roleName(u.role)}」改为「${roleName(role)}」吗？改完后该账号下次登录生效。`,
        confirmText: '确认修改'
    })
    if (!ok) {
        event.target.value = u.role
        return
    }
    userSaving.value = u.userId
    try {
        await updateUserRole(u.userId, role, operatorId.value)
        ui.success('角色修改成功')
        await loadUsers()
    } catch (e) {
        ui.error(e.message)
        event.target.value = u.role
    } finally {
        userSaving.value = ''
    }
}

// 启用 / 停用：确认 → 调后端 → 刷新列表
async function toggleStatus(u) {
    const next = u.status === 1 ? 0 : 1
    const ok = await ui.confirm({
        title: next === 0 ? '停用账号' : '启用账号',
        description: next === 0
            ? `确定停用「${u.name}（${u.userId}）」吗？停用后该账号无法登录。`
            : `确定启用「${u.name}（${u.userId}）」吗？`,
        confirmText: next === 0 ? '停用' : '启用',
        danger: next === 0
    })
    if (!ok) return
    userSaving.value = u.userId
    try {
        await updateUserStatus(u.userId, next, operatorId.value)
        ui.success(next === 0 ? '已停用' : '已启用')
        await loadUsers()
    } catch (e) {
        ui.error(e.message)
    } finally {
        userSaving.value = ''
    }
}

// ============ 部门管理 ============
const depts = ref([])
const deptLoading = ref(false)
const deptSaving = ref('')
const deptsLoaded = ref(false)
const newName = ref('')

const renameOpen = ref(false)
const renameTarget = ref(null)
const renameValue = ref('')

const managerOpen = ref(false)
const managerTarget = ref(null)
const managerValue = ref('')

// 拉取部门列表，并同步刷新全站下拉框共用的 auth.deptList
async function loadDepts() {
    deptLoading.value = true
    try {
        depts.value = await listDepts()
        const names = await listDeptNames()
        if (Array.isArray(names) && names.length) auth.deptList = names
        deptsLoaded.value = true
    } catch (e) {
        ui.error(e.message)
    } finally {
        deptLoading.value = false
    }
}

async function handleAdd() {
    const name = newName.value.trim()
    if (!name) {
        ui.warn('请输入部门名称')
        return
    }
    deptSaving.value = 'new'
    try {
        await addDept(name, operatorId.value)
        ui.success('新增部门成功')
        newName.value = ''
        await loadDepts()
    } catch (e) {
        ui.error(e.message)
    } finally {
        deptSaving.value = ''
    }
}

function openRename(d) {
    renameTarget.value = d
    renameValue.value = d.name
    renameOpen.value = true
}

async function submitRename() {
    const d = renameTarget.value
    if (!d) return
    const name = renameValue.value.trim()
    if (!name) {
        ui.warn('部门名称不能为空')
        return
    }
    if (name === d.name) {
        renameOpen.value = false
        return
    }
    const ok = await ui.confirm({
        title: '部门改名',
        description: `确定将「${d.name}」改名为「${name}」吗？系统会自动同步该部门下所有教师档案和账号。`,
        confirmText: '确认改名'
    })
    if (!ok) return
    deptSaving.value = d.id
    try {
        await renameDept(d.id, name, operatorId.value)
        ui.success('改名成功，教师档案与账号已同步更新')
        renameOpen.value = false
        await loadDepts()
    } catch (e) {
        ui.error(e.message)
    } finally {
        deptSaving.value = ''
    }
}

function openManager(d) {
    managerTarget.value = d
    managerValue.value = d.managerUserId || ''
    managerOpen.value = true
}

async function submitManager() {
    const d = managerTarget.value
    if (!d) return
    const userId = managerValue.value.trim()
    if (!userId) {
        ui.warn('请输入账号工号')
        return
    }
    const ok = await ui.confirm({
        title: '设置部门管理员',
        description: `确定将账号「${userId}」设为「${d.name}」的部门管理员吗？该部门原管理员将自动降级，新管理员重新登录后生效。`,
        confirmText: '确认设置'
    })
    if (!ok) return
    deptSaving.value = d.id
    try {
        await setDeptManager(d.id, userId, operatorId.value)
        ui.success('设置成功，该账号重新登录后生效')
        managerOpen.value = false
        await loadDepts()
    } catch (e) {
        ui.error(e.message)
    } finally {
        deptSaving.value = ''
    }
}

async function handleDelete(d) {
    const ok = await ui.confirm({
        title: '删除部门',
        description: `确定删除部门「${d.name}」吗？若该部门下还有教师或账号，系统会拒绝删除。`,
        confirmText: '删除',
        danger: true
    })
    if (!ok) return
    deptSaving.value = d.id
    try {
        await deleteDept(d.id, operatorId.value)
        ui.success('删除成功')
        await loadDepts()
    } catch (e) {
        ui.error(e.message)
    } finally {
        deptSaving.value = ''
    }
}

// 页签数据按需加载：切到对应页签时才拉取，回到已加载的页签不重复请求
watch(active, key => {
    if (key === 'account' && !usersLoaded.value) loadUsers()
    if (key === 'dept' && !deptsLoaded.value) loadDepts()
}, { immediate: true })
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="系统管理"
      sub="教师档案、账号权限、部门字典统一维护；部门改名会自动同步教师档案与账号，删除前需先转移人员"
    >
      <template #actions>
        <AppButton
          v-if="active === 'account'"
          @click="addUserOpen = true"
        >
          新增账号
        </AppButton>
      </template>
    </PageHeader>

    <AppTabs
      v-model="active"
      :items="tabs"
    />

    <!-- 教师信息：列表、分页与校级操作由 Directory 自行处理 -->
    <Directory
      v-if="active === 'teacher'"
      embedded
    />

    <!-- 账号与权限 -->
    <template v-else-if="active === 'account'">
      <div class="sec-head">
        <span class="sec-no">01</span>
        <span class="sec-head__text">四级权限概览</span>
      </div>
      <div class="grid grid-cols-1 md:grid-cols-4 gap-4 mb-5 stagger">
        <StatCard
          label="校级管理者"
          :value="adminCount"
          unit="人"
          meta="系统固定，不可在此修改"
        />
        <StatCard
          label="人事管理员"
          :value="hrCount"
          unit="人"
          meta="全校审核与只读查询，可由校级设置"
        />
        <StatCard
          label="部门管理者"
          :value="deptCount"
          unit="人"
          meta="可由校级设置"
        />
        <StatCard
          label="青年教师"
          :value="teacherCount"
          unit="人"
          meta="可由校级设置"
        />
      </div>

      <div class="sec-head">
        <span class="sec-no">02</span>
        <span class="sec-head__text">账号列表</span>
      </div>
      <div class="card">
        <div class="filter">
          <div class="filter__field">
            <label for="acc-kw">关键词</label>
            <input
              id="acc-kw"
              v-model="draft.keyword"
              class="input"
              placeholder="工号 / 姓名"
              @keyup.enter="searchUsers"
            />
          </div>
          <div class="filter__field">
            <label for="acc-role">角色</label>
            <select
              id="acc-role"
              v-model="draft.role"
              class="select"
            >
              <option value="">
                全部角色
              </option>
              <option value="admin">
                {{ roleName('admin') }}
              </option>
              <option value="dept">
                {{ roleName('dept') }}
              </option>
              <option value="hr">
                {{ roleName('hr') }}
              </option>
              <option value="teacher">
                {{ roleName('teacher') }}
              </option>
            </select>
          </div>
          <div class="filter__field">
            <label for="acc-dept">部门</label>
            <select
              id="acc-dept"
              v-model="draft.dept"
              class="select"
            >
              <option value="">
                全部部门
              </option>
              <option
                v-for="d in auth.deptList"
                :key="d"
                :value="d"
              >
                {{ d }}
              </option>
            </select>
          </div>
          <AppButton
            size="sm"
            @click="searchUsers"
          >
            查询
          </AppButton>
          <AppButton
            variant="outline"
            size="sm"
            @click="resetUsers"
          >
            重置
          </AppButton>
        </div>

        <LoadingBlock
          v-if="userLoading"
          :rows="6"
        />
        <EmptyState
          v-else-if="!pageRows.length"
          title="暂无账号"
          hint="请调整筛选条件，或新增一个账号"
        />

        <div
          v-else
          class="table-wrap"
        >
          <table class="data-table">
            <thead>
              <tr>
                <th>工号</th>
                <th>姓名</th>
                <th>所属部门</th>
                <th>角色权限</th>
                <th>账号状态</th>
                <th style="text-align: right">
                  操作
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="u in pageRows"
                :key="u.userId"
              >
                <td class="mono">
                  {{ u.userId }}
                </td>
                <td class="is-strong">
                  {{ u.name }}
                </td>
                <td>{{ u.dept || '—' }}</td>
                <td>
                  <AppTag
                    v-if="u.role === 'admin'"
                    type="navy"
                    :text="roleName('admin')"
                  />
                  <select
                    v-else
                    class="select"
                    style="height: 30px; width: 130px"
                    :value="u.role"
                    :disabled="userSaving === u.userId"
                    @change="changeRole(u, $event)"
                  >
                    <option value="dept">
                      {{ roleName('dept') }}
                    </option>
                    <option value="hr">
                      {{ roleName('hr') }}
                    </option>
                    <option value="teacher">
                      {{ roleName('teacher') }}
                    </option>
                  </select>
                </td>
                <td>
                  <AppTag
                    v-if="u.status === 1"
                    type="ok"
                    text="正常"
                  />
                  <AppTag
                    v-else
                    type="muted"
                    text="停用"
                  />
                </td>
                <td>
                  <div
                    class="row-actions"
                    style="justify-content: flex-end"
                  >
                    <span
                      v-if="u.role === 'admin'"
                      class="hint"
                    >—</span>
                    <AppButton
                      v-else
                      variant="outline"
                      size="sm"
                      :loading="userSaving === u.userId"
                      @click="toggleStatus(u)"
                    >
                      {{ u.status === 1 ? '停用' : '启用' }}
                    </AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <Pagination
          v-if="!userLoading && pageRows.length"
          :total="filtered.length"
          :page="pageNum"
          :pages="pages"
          :page-size="pageSize"
          @change="goPage"
        />
      </div>
    </template>

    <!-- 部门管理 -->
    <template v-else>
      <div class="sec-head">
        <span class="sec-no">01</span>
        <span class="sec-head__text">部门字典</span>
      </div>
      <div class="card">
        <div class="filter">
          <div class="filter__field">
            <label for="dept-new">新增部门</label>
            <input
              id="dept-new"
              v-model="newName"
              class="input"
              placeholder="输入新部门名称"
              style="min-width: 220px"
              @keyup.enter="handleAdd"
            />
          </div>
          <AppButton
            size="sm"
            :loading="deptSaving === 'new'"
            @click="handleAdd"
          >
            新增部门
          </AppButton>
          <span class="toolbar__spacer"></span>
          <span class="hint">共 {{ depts.length }} 个部门</span>
        </div>

        <LoadingBlock
          v-if="deptLoading"
          :rows="5"
        />
        <EmptyState
          v-else-if="!depts.length"
          title="暂无部门"
          hint="先在左上方输入部门名称新增"
        />

        <div
          v-else
          class="table-wrap"
        >
          <table class="data-table">
            <thead>
              <tr>
                <th style="width: 72px">
                  序号
                </th>
                <th>部门名称</th>
                <th>部门管理员</th>
                <th style="text-align: right">
                  操作
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(d, idx) in depts"
                :key="d.id"
              >
                <td class="mono hint">
                  {{ idx + 1 }}
                </td>
                <td class="is-strong">
                  {{ d.name }}
                </td>
                <td>
                  <AppTag
                    v-if="d.managerName"
                    type="warn"
                    :text="`${d.managerName}（${d.managerUserId}）`"
                  />
                  <span
                    v-else
                    class="hint"
                  >未设置</span>
                </td>
                <td>
                  <div
                    class="row-actions"
                    style="justify-content: flex-end"
                  >
                    <button
                      class="link-btn"
                      :disabled="deptSaving === d.id"
                      @click="openManager(d)"
                    >
                      设置管理员
                    </button>
                    <button
                      class="link-btn"
                      :disabled="deptSaving === d.id"
                      @click="openRename(d)"
                    >
                      改名
                    </button>
                    <button
                      class="link-btn link-btn--danger"
                      :disabled="deptSaving === d.id"
                      @click="handleDelete(d)"
                    >
                      删除
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- 改名弹窗 -->
      <AppModal
        v-model:open="renameOpen"
        title="部门改名"
        :sub="renameTarget ? `当前名称：${renameTarget.name}` : ''"
        width="480px"
      >
        <label
          class="field-label"
          for="dept-rename"
        >新部门名称</label>
        <input
          id="dept-rename"
          v-model="renameValue"
          class="input"
          placeholder="请输入新名称"
        />
        <div class="hint mt-2">
          改名后系统会自动同步该部门下所有教师档案和账号。
        </div>
        <template #footer>
          <AppButton
            variant="outline"
            @click="renameOpen = false"
          >
            取消
          </AppButton>
          <AppButton
            :loading="deptSaving === renameTarget?.id"
            @click="submitRename"
          >
            确认改名
          </AppButton>
        </template>
      </AppModal>

      <!-- 设置部门管理员弹窗 -->
      <AppModal
        v-model:open="managerOpen"
        title="设置部门管理员"
        :sub="managerTarget ? `部门：${managerTarget.name}` : ''"
        width="480px"
      >
        <label
          class="field-label"
          for="dept-manager"
        >账号工号</label>
        <input
          id="dept-manager"
          v-model="managerValue"
          class="input"
          placeholder="请输入现有账号工号"
        />
        <div class="note mt-3">
          <div>
            <div class="note__title">
              权限说明
            </div>
            该部门原管理员将自动降级为青年教师，新管理员登录后只能查看本部门数据。
          </div>
        </div>
        <template #footer>
          <AppButton
            variant="outline"
            @click="managerOpen = false"
          >
            取消
          </AppButton>
          <AppButton
            :loading="deptSaving === managerTarget?.id"
            @click="submitManager"
          >
            确认设置
          </AppButton>
        </template>
      </AppModal>
    </template>

    <AddUserModal
      v-model:open="addUserOpen"
      @created="loadUsers"
    />
  </div>
</template>
