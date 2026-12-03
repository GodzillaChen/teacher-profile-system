import { reactive } from 'vue'

// @author skye17
// 全局状态中心（替代原 HTML 中的全局变量 currentUser / currentMenu 及弹窗 class 切换）
// reactive 让对象变成响应式：任何组件修改这里的值，引用它的界面都会自动更新

// 刷新页面后从 localStorage 恢复登录用户：
// token 存在但用户信息解析失败时返回 null，App.vue 会退回登录页
function restoreUser() {
    try {
        const raw = localStorage.getItem('tp_user')
        return raw ? JSON.parse(raw) : null
    } catch (e) {
        return null
    }
}

export const store = reactive({
    // 登录 token：由 http.js 请求拦截器自动放进 Authorization 头
    token: localStorage.getItem('tp_token') || '',
    currentUser: restoreUser(), // 当前登录用户对象（null = 未登录，App.vue 据此切换登录页/主系统）
    currentMenu: '',          // 当前激活菜单的 key（对应 constants.js 中 menuConfig 的 key）

    // ---------- 弹窗显隐状态 ----------
    showPwdModal: false,      // 修改密码弹窗
    teacherInfoModalType: '', // 教师信息弹窗：''隐藏 / 'add'新增 / 'edit'编辑 / 'view'查看
    showImportModal: false,   // 批量导入弹窗
    showAddUserModal: false,  // 新增账号弹窗

    // ---------- 教师信息弹窗的表单数据（对接后端 /api/teachers） ----------
    // 三个弹窗角色共用同一份表单：新增时填默认值，编辑/查看时填选中行的数据
    // 字段名与后端 Teacher 实体一致，保存时可直接作为请求体提交
    teacherForm: {
        empNo: '', name: '', gender: '男', age: null, ethnicity: '汉族',
        political: '群众', phone: '', employDate: '', quitDate: '',
        teachYears: null, title: '', dept: '', employStatus: '在职',
        postCategory: '', teacherType: '', ethicsIssue: 0, ethicsRemark: '',
        teachCert: '', jobCert: '', education: '', degree: '',
        studyType: '', graduateSchool: '', major: ''
    },
    editingTeacherId: null,   // 编辑/查看模式对应的后端主键 id；新增时为 null
    teacherListVersion: 0,    // 教师列表"刷新信号"：新增/编辑/删除成功后 +1，列表页 watch 它自动重新查询
    userListVersion: 0,       // 账号列表"刷新信号"：新增账号成功后 +1，账号管理页 watch 它自动重新查询

    // ---------- 部门字典（动态可配置） ----------
    // 默认值兜底（与后端种子数据一致）；登录进入主系统后由 MainLayout 拉取
    // /api/depts/names 覆盖，部门管理页改名后也会同步刷新，所有页面下拉框共用这一份
    deptList: ['智能控制与应用', '先进装备制造', '数字信息与服务', '公共基础']
})
