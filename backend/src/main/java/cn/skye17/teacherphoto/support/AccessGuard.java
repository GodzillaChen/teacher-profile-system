// @author skye17
// 统一访问控制：所有"按工号 / 按部门"的读写接口都先经过这里判定，
// 避免各 Service 各写一套 assertCanView，导致权限口径不一致。
// 三级规则：admin 全校；dept 仅本部门；teacher 仅本人（且不可维护业务数据）。
package cn.skye17.teacherphoto.support;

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
public class AccessGuard {

    private final TeacherMapper teacherMapper;

    /** 当前登录账号；未登录直接拒绝（正常请求已由 AuthInterceptor 拦截，这里兜底） */
    public User current() {
        User user = AuthContext.get();
        if (user == null) {
            throw new IllegalArgumentException("登录已失效，请重新登录");
        }
        return user;
    }

    /** 仅校级管理员 */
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

    /** 查询某教师数据：admin 全校；dept 本部门；teacher 仅本人 */
    public void assertCanViewTeacher(String empNo) {
        User user = current();
        if (isBlank(empNo)) {
            throw new IllegalArgumentException("工号不能为空");
        }
        if ("admin".equals(user.getRole())) {
            return;
        }
        Teacher teacher = requireTeacher(empNo);
        if ("dept".equals(user.getRole())) {
            if (!Objects.equals(teacher.getDept(), user.getDept())) {
                throw new ForbiddenException("无权查看其他部门教师的数据");
            }
            return;
        }
        if (!Objects.equals(user.getEmpNo(), empNo.trim())) {
            throw new ForbiddenException("只能查看本人的数据");
        }
    }

    /** 维护某教师业务数据：admin 全校；dept 本部门；teacher 一律拒绝 */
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

    /** 查看某部门统计：admin 全校；dept 仅本部门；teacher 拒绝 */
    public void assertCanViewDept(String dept) {
        User user = assertManager();
        if ("dept".equals(user.getRole()) && !Objects.equals(dept, user.getDept())) {
            throw new ForbiddenException("只能查看本部门数据");
        }
    }

    /**
     * 管理端列表的部门范围：部门管理者强制本部门（忽略前端传值），校级按传入部门或全校
     */
    public String managerDept(String requestedDept) {
        User user = assertManager();
        if ("dept".equals(user.getRole())) {
            return user.getDept();
        }
        return isBlank(requestedDept) ? null : requestedDept.trim();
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
