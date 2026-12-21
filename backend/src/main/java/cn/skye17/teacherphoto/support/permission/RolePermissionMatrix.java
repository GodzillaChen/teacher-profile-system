// @author skye17
// 角色 × 权限点矩阵：全站唯一的权限事实来源（不建角色表、不建权限表）
// 单元格 = 该角色在此权限点上的范围，未列出的权限点一律 NONE（失败关闭）
//
// 边界设计（与方案文档 §2.4 一致）：
//   admin 校级：全部 ALL，并兜底审核
//   hr    人事：读全校 + 审核成果/继续教育，不写业务数据、不碰系统管理（避免自己给自己授权）
//   dept  部门：本部门读写与数据维护，但没有任何审核权（审核权唯一归人事）
//   teacher 教师：仅本人，不可审核
package cn.skye17.teacherphoto.support.permission;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RolePermissionMatrix {

    /** 角色 → (权限点 → 范围) */
    private static final Map<String, Map<Permission, Scope>> MATRIX = new LinkedHashMap<>();

    static {
        // ---------- 校级管理者：全校治理 + 兜底审核 ----------
        Map<Permission, Scope> admin = new EnumMap<>(Permission.class);
        for (Permission p : Permission.values()) {
            admin.put(p, Scope.ALL);
        }
        MATRIX.put("admin", admin);

        // ---------- 人事管理员：全校只读 + 唯一常规审核人 ----------
        Map<Permission, Scope> hr = new EnumMap<>(Permission.class);
        hr.put(Permission.PROFILE_READ, Scope.ALL);
        hr.put(Permission.CERT_READ, Scope.ALL);
        hr.put(Permission.EDU_READ, Scope.ALL);
        hr.put(Permission.EDU_AUDIT, Scope.ALL);
        hr.put(Permission.ACHIEVEMENT_READ, Scope.ALL);
        hr.put(Permission.ACHIEVEMENT_AUDIT, Scope.ALL);
        hr.put(Permission.DASHBOARD_READ, Scope.ALL);
        MATRIX.put("hr", hr);

        // ---------- 部门管理者：本部门数据与培养，无审核权 ----------
        Map<Permission, Scope> dept = new EnumMap<>(Permission.class);
        dept.put(Permission.PROFILE_READ, Scope.DEPT);
        dept.put(Permission.PROFILE_WRITE, Scope.DEPT);
        dept.put(Permission.CERT_READ, Scope.DEPT);
        dept.put(Permission.CERT_WRITE, Scope.DEPT);
        dept.put(Permission.EDU_READ, Scope.DEPT);
        dept.put(Permission.EDU_WRITE, Scope.DEPT);
        dept.put(Permission.ACHIEVEMENT_READ, Scope.DEPT);
        dept.put(Permission.ACHIEVEMENT_WRITE, Scope.DEPT);
        dept.put(Permission.PLAN_READ, Scope.DEPT);
        dept.put(Permission.PLAN_WRITE, Scope.DEPT);
        dept.put(Permission.DASHBOARD_READ, Scope.DEPT);
        dept.put(Permission.DASHBOARD_WRITE, Scope.DEPT);
        MATRIX.put("dept", dept);

        // ---------- 青年教师：仅本人 ----------
        Map<Permission, Scope> teacher = new EnumMap<>(Permission.class);
        teacher.put(Permission.PROFILE_READ, Scope.SELF);
        teacher.put(Permission.PROFILE_WRITE, Scope.SELF);
        teacher.put(Permission.CERT_READ, Scope.SELF);
        teacher.put(Permission.CERT_WRITE, Scope.SELF);
        teacher.put(Permission.EDU_READ, Scope.SELF);
        teacher.put(Permission.EDU_WRITE, Scope.SELF);
        teacher.put(Permission.ACHIEVEMENT_READ, Scope.SELF);
        teacher.put(Permission.ACHIEVEMENT_WRITE, Scope.SELF);
        teacher.put(Permission.PLAN_READ, Scope.SELF);
        teacher.put(Permission.PLAN_WRITE, Scope.SELF);
        teacher.put(Permission.DASHBOARD_READ, Scope.SELF);
        MATRIX.put("teacher", teacher);
    }

    private RolePermissionMatrix() {
    }

    /** 某角色在某权限点上的范围；未知角色或未配置一律 NONE */
    public static Scope scopeOf(String role, Permission permission) {
        if (role == null || permission == null) {
            return Scope.NONE;
        }
        Map<Permission, Scope> row = MATRIX.get(role);
        if (row == null) {
            return Scope.NONE;
        }
        return row.getOrDefault(permission, Scope.NONE);
    }

    /**
     * 登录响应下发的权限清单：[{code:'achievement:audit', scope:'ALL'}, ...]
     * 只下发非 NONE 的权限点，前端据此渲染菜单与按钮
     */
    public static List<Map<String, String>> permissionsOf(String role) {
        List<Map<String, String>> list = new ArrayList<>();
        Map<Permission, Scope> row = role == null ? null : MATRIX.get(role);
        if (row == null) {
            return list;
        }
        for (Permission p : Permission.values()) {
            Scope scope = row.get(p);
            if (scope == null || scope == Scope.NONE) {
                continue;
            }
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", p.getCode());
            item.put("scope", scope.name());
            list.add(item);
        }
        return list;
    }
}
