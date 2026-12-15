// @author skye17
// 业务层接口：账号能力——登录校验、查询全部账号、新增账号
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.User;

import java.util.List;

public interface UserService {

    /**
     * 登录校验：按工号查账号 → 比对密码 → 检查账号状态
     * @param userId   登录工号
     * @param password 登录密码
     * @return 登录成功的账号信息（password 已清空，绝不回传给前端）
     * @throws IllegalArgumentException 工号不存在 / 密码错误 / 账号已停用时抛出
     */
    User login(String userId, String password);

    /**
     * 查询全部账号（仅校级管理员；账号管理页表格的数据源）
     * @param operatorId 操作人登录工号（后端校验必须是 admin，防止教师枚举账号）
     * @return 账号列表（password 已清空），按主键升序 = admin 在前、教师账号在后
     */
    List<User> listAll(String operatorId);

    /**
     * 新增账号（仅校级管理员）
     * @param user       前端提交的账号信息
     * @param operatorId 操作人登录工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级 / 必填项为空 / 角色非法 / 登录工号已存在时抛出
     */
    void addUser(User user, String operatorId);

    /**
     * 修改账号角色权限（三级权限规则：仅校级管理员可操作，且只能设置下面两级账号）
     * @param operatorId   操作人工号（后端校验其角色必须为 admin，防止越权）
     * @param targetUserId 被修改的账号工号
     * @param role         目标角色（仅允许 dept / teacher）
     * @throws IllegalArgumentException 操作人非校级 / 目标账号不存在或为校级 / 角色非法时抛出
     */
    void updateRole(String operatorId, String targetUserId, String role);

    /**
     * 启用 / 停用账号（仅校级管理员可操作；校级账号本身不在此管理范围）
     * @param operatorId   操作人工号（后端校验其角色必须为 admin）
     * @param targetUserId 被修改的账号工号
     * @param status       目标状态：1 正常 / 0 停用
     * @throws IllegalArgumentException 操作人非校级 / 目标账号非法 / 状态值非法时抛出
     */
    void updateStatus(String operatorId, String targetUserId, Integer status);

    /**
     * 修改当前登录账号密码
     * @param userId      登录工号（取自登录态）
     * @param oldPassword 原密码（必须与库中一致）
     * @param newPassword 新密码（至少 6 位，且不能与原密码相同）
     */
    void changePassword(String userId, String oldPassword, String newPassword);
}
