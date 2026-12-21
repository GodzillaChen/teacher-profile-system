// @author skye17
// 统一权限断言入口：所有业务域读写/审核都经这里判定，替代散落在各 Service 的
// requireManager / assertCanView / role == 判断，避免"同一件事三套口径"
// 判定顺序：NONE 拒绝 → ALL 放行 → DEPT 比部门 → SELF 比本人
package cn.skye17.teacherphoto.support.permission;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.ForbiddenException;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class PermissionGuard {

    private final TeacherMapper teacherMapper;

    /** 当前登录账号；未登录直接拒绝（正常请求已由 AuthInterceptor 拦截，这里兜底） */
    public User current() {
        User user = AuthContext.get();
        if (user == null) {
            throw new IllegalArgumentException("登录已失效，请重新登录");
        }
        return user;
    }

    /** 当前账号在某权限点上的范围（NONE 表示没有该权限） */
    public Scope scopeOf(Permission permission) {
        return RolePermissionMatrix.scopeOf(current().getRole(), permission);
    }

    /** 要求具备该权限点（范围不限），否则 403 */
    public User require(Permission permission) {
        User user = current();
        if (scopeOf(permission) == Scope.NONE) {
            throw new ForbiddenException("当前角色无「" + permission.getLabel() + "」权限");
        }
        return user;
    }

    /** 要求管理级范围（ALL 或 DEPT），用于"管理端列表/汇总"这类不针对具体教师的数据 */
    public User requireManager(Permission permission) {
        User user = current();
        Scope scope = scopeOf(permission);
        if (scope != Scope.ALL && scope != Scope.DEPT) {
            throw new ForbiddenException("当前角色无「" + permission.getLabel() + "」管理权限");
        }
        return user;
    }

    /**
     * 管理端列表的部门范围：DEPT 强制本部门（忽略前端传值），ALL 按传入部门或全校
     * 用于教师列表、部门统计、审核列表这类"可跨部门"的查询
     */
    public String scopeDept(Permission permission, String requestedDept) {
        User user = current();
        Scope scope = scopeOf(permission);
        if (scope == Scope.DEPT) {
            return user.getDept();
        }
        if (scope == Scope.ALL) {
            return isBlank(requestedDept) ? null : requestedDept.trim();
        }
        throw new ForbiddenException("当前角色无「" + permission.getLabel() + "」权限");
    }

    /**
     * 针对某位教师的数据：ALL 全校；DEPT 本部门；SELF 仅本人；NONE 拒绝
     * @param permission 该业务域对应的权限点（读用 xxx:read，写用 xxx:write）
     * @param empNo      资料所属教师工号
     */
    public void assertTeacher(Permission permission, String empNo) {
        User user = current();
        if (isBlank(empNo)) {
            throw new IllegalArgumentException("工号不能为空");
        }
        String targetEmpNo = empNo.trim();
        Scope scope = scopeOf(permission);
        switch (scope) {
            case ALL -> {
                return;
            }
            case DEPT -> {
                Teacher teacher = requireTeacher(targetEmpNo);
                if (!Objects.equals(teacher.getDept(), user.getDept())) {
                    throw new ForbiddenException("无权查看其他部门教师的数据");
                }
            }
            case SELF -> {
                if (!Objects.equals(user.getEmpNo(), targetEmpNo)) {
                    throw new ForbiddenException("只能查看本人的数据");
                }
            }
            default -> throw new ForbiddenException("当前角色无「" + permission.getLabel() + "」权限");
        }
    }

    /** 按工号取教师档案，不存在直接报错 */
    public Teacher requireTeacher(String empNo) {
        Teacher teacher = teacherMapper.selectOne(new LambdaQueryWrapper<Teacher>()
                .eq(Teacher::getEmpNo, empNo.trim()));
        if (teacher == null) {
            throw new IllegalArgumentException("工号 " + empNo + " 对应的教师档案不存在");
        }
        return teacher;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
