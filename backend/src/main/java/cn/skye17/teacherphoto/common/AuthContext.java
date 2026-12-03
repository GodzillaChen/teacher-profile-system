// @author skye17
// 登录态上下文：拦截器校验 token 通过后，把当前账号放进 ThreadLocal，
// Controller / Service 从这里取身份，不再信任请求参数里的 operatorId / empNo。
// 线程复用（Tomcat 线程池）下必须在请求结束时 clear()，否则会串号。
package cn.skye17.teacherphoto.common;

import cn.skye17.teacherphoto.entity.User;

public final class AuthContext {

    private static final ThreadLocal<User> CURRENT = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(User user) {
        CURRENT.set(user);
    }

    public static User get() {
        return CURRENT.get();
    }

    /** 当前登录账号（登录工号，如 admin / teacher01） */
    public static String getUserId() {
        User user = CURRENT.get();
        return user == null ? null : user.getUserId();
    }

    /** 当前账号关联的教师工号（管理类账号为 null） */
    public static String getEmpNo() {
        User user = CURRENT.get();
        return user == null ? null : user.getEmpNo();
    }

    /** 教师填报类操作用：账号未关联教师档案时直接拒绝 */
    public static String requireEmpNo() {
        String empNo = getEmpNo();
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("当前账号未关联教师档案，无法执行该操作");
        }
        return empNo;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
