// @author skye17
// 权限点枚举：<业务域>:<动作>，共 17 个
// 范围不写在权限码里，而是由 RolePermissionMatrix 给出该角色在此权限点上的 Scope
package cn.skye17.teacherphoto.support.permission;

public enum Permission {

    PROFILE_READ("profile:read", "查看教师档案"),
    PROFILE_WRITE("profile:write", "修改教师档案"),
    PROFILE_MANAGE("profile:manage", "新增/删除/导入教师"),

    CERT_READ("cert:read", "查看资格证书"),
    CERT_WRITE("cert:write", "维护资格证书"),

    EDU_READ("edu:read", "查看继续教育"),
    EDU_WRITE("edu:write", "维护继续教育"),
    EDU_AUDIT("edu:audit", "审核继续教育"),

    ACHIEVEMENT_READ("achievement:read", "查看教科研成果"),
    ACHIEVEMENT_WRITE("achievement:write", "维护教科研成果"),
    ACHIEVEMENT_AUDIT("achievement:audit", "审核教科研成果"),

    PLAN_READ("plan:read", "查看计划任务"),
    PLAN_WRITE("plan:write", "维护计划任务"),

    DASHBOARD_READ("dashboard:read", "查看看板统计"),
    DASHBOARD_WRITE("dashboard:write", "维护课时等权重数据"),

    SYSTEM_READ("system:read", "查看系统数据（账号/部门/日志）"),
    SYSTEM_WRITE("system:write", "维护系统数据（账号/部门/日志）");

    private final String code;
    private final String label;

    Permission(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}
