// @author skye17
// 统一访问控制（过渡兼容层）：保留原有方法签名，内部逐步改为按权限点判定
// 三级规则：admin 全校；hr 全校只读；dept 仅本部门；teacher 仅本人
// 说明：assertAdmin / assertManager 仍是白名单（admin、admin+dept），
//       所以任何"忘了迁移"的调用点对新角色 hr 都是 403（失败关闭），不会放大权限
package cn.skye17.teacherphoto.support;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.ForbiddenException;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class AccessGuard {

    private final PermissionGuard permissionGuard;

    /** 当前登录账号；未登录直接拒绝（正常请求已由 AuthInterceptor 拦截，这里兜底） */
    public User current() {
        User user = AuthContext.get();
        if (user == null) {
            throw new IllegalArgumentException("登录已失效，请重新登录");
        }
        return user;
    }

    /** 仅校级管理员（账号/部门/教师增删等治理类操作保持白名单，hr 一律拒绝） */
    public User assertAdmin() {
        User user = current();
        if (!"admin".equals(user.getRole())) {
            throw new ForbiddenException("仅校级管理员可执行该操作");
        }
        return user;
    }

    /** 校级或部门管理者（管理端接口）：白名单放行，角色异常一律拒绝 */
    public User assertManager() {
        User user = current();
        if (!"admin".equals(user.getRole()) && !"dept".equals(user.getRole())) {
            throw new ForbiddenException("仅校级或部门管理者可执行该操作");
        }
        return user;
    }

    /** 查询某教师数据：admin/hr 全校；dept 本部门；teacher 仅本人 */
    public void assertCanViewTeacher(String empNo) {
        permissionGuard.assertTeacher(Permission.PROFILE_READ, empNo);
    }

    /** 维护某教师业务数据：admin 全校；dept 本部门；teacher / hr 一律拒绝 */
    public void assertCanManageTeacher(String empNo) {
        User user = assertManager();
        if (isBlank(empNo)) {
            throw new IllegalArgumentException("工号不能为空");
        }
        if ("admin".equals(user.getRole())) {
            return;
        }
        Teacher teacher = requireTeacher(empNo);
        if (!Objects.equals(teacher.getDept(), user.getDept())) {
            throw new ForbiddenException("只能维护本部门教师的数据");
        }
    }

    /** 查看某部门统计：admin/hr 全校；dept 仅本部门；teacher 拒绝 */
    public void assertCanViewDept(String dept) {
        permissionGuard.scopeDept(Permission.DASHBOARD_READ, dept);
    }

    /**
     * 管理端列表的部门范围：部门管理者强制本部门（忽略前端传值），校级/人事按传入部门或全校
     */
    public String managerDept(String requestedDept) {
        return permissionGuard.scopeDept(Permission.PROFILE_READ, requestedDept);
    }

    /** 按工号取教师档案，不存在直接报错 */
    public Teacher requireTeacher(String empNo) {
        return permissionGuard.requireTeacher(empNo);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
