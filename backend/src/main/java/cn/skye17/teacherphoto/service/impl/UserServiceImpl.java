// @author skye17
// 业务层实现：登录校验 + 账号列表 + 新增账号
// 教学要点：登录为什么不一条 SQL "WHERE user_id=? AND password=?" 查完？
//   分步查能把"账号不存在 / 密码错误 / 账号停用"三种失败原因分开提示，
//   用户体验更好；代价是多一次查询，单表按唯一索引查，开销可忽略
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.UserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;

    /**
     * 页面可创建的账号角色只有下面三级：
     * 校级账号由数据库种子数据直接维护（import_users.sql），
     * 不允许任何人通过接口新增/修改出新的校级权限，防止权限被随意放大
     * hr（人事管理员）由校级创建，具备全校只读 + 审核权，但无系统管理权
     */
    private static final Set<String> CREATABLE_ROLES = Set.of("teacher", "dept", "hr");

    @Override
    public User login(String userId, String password) {
        // 1. 基础校验：工号和密码都必须非空
        if (isBlank(userId) || isBlank(password)) {
            throw new IllegalArgumentException("请输入工号和密码");
        }

        // 2. 按登录工号查找账号（user_id 有唯一索引，最多一条）
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, userId));
        if (user == null) {
            throw new IllegalArgumentException("账号不存在，请检查工号");
        }

        // 3. 比对密码（演示项目明文比对；生产环境应对密码做 BCrypt 等加密后比对）
        if (!Objects.equals(user.getPassword(), password)) {
            throw new IllegalArgumentException("密码错误");
        }

        // 4. 状态检查：停用账号不允许登录
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new IllegalArgumentException("账号已停用，请联系管理员");
        }

        // 5. 脱敏后返回：密码字段清空，保证它永远不会出现在接口响应里
        user.setPassword(null);
        return user;
    }

    @Override
    public List<User> listAll(String operatorId) {
        // 权限：仅校级管理员可枚举账号，避免教师/部门账号通过接口获取全员账号信息
        requireAdmin(operatorId);
        // 按主键升序：admin/dept01 在前，teacher01~05 在后，与演示账号顺序一致
        List<User> users = userMapper.selectList(
                new LambdaQueryWrapper<User>().orderByAsc(User::getId));
        // 列表同样要脱敏：任何接口都不应该把密码带出去
        users.forEach(u -> u.setPassword(null));
        return users;
    }

    /**
     * 新增账号（防重三件套：必填校验 → 先查后插友好提示 → 唯一索引兜底）
     * 与 TeacherServiceImpl.addTeacher 同一套模式，主键同样强制由数据库自增分配
     */
    @Override
    public void addUser(User user, String operatorId) {
        // 0. 权限：仅校级管理员可新增账号
        requireAdmin(operatorId);
        // 1. 基础校验：登录工号、姓名、初始密码必填
        if (isBlank(user.getUserId()) || isBlank(user.getName()) || isBlank(user.getPassword())) {
            throw new IllegalArgumentException("登录工号、姓名、初始密码为必填项");
        }
        // 2. 角色合法性校验（角色决定登录后加载哪套菜单，传错会导致页面空白；
        //    校级账号只能通过种子数据维护，页面只能创建下面两级）
        if (user.getRole() == null || !CREATABLE_ROLES.contains(user.getRole())) {
            throw new IllegalArgumentException("角色必须是 teacher/dept/hr 之一（校级账号不可通过页面创建）");
        }
        // 3. 友好查重：登录工号全表唯一
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUserId, user.getUserId()));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("登录工号 " + user.getUserId() + " 已存在，请勿重复添加");
        }
        // 4. 防御：主键必须由数据库自增分配，强制清空客户端传来的 id（防止表单残留旧 id）
        user.setId(null);
        // 5. 落库；极端并发下撞了唯一索引，转为可读的错误信息
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("登录工号 " + user.getUserId() + " 已存在，请勿重复添加");
        }
    }

    /** 字符串判空（null、空串、纯空格都算空） */
    private boolean isBlank(String s) {
        return Objects.isNull(s) || s.isBlank();
    }

    // ============================================================
    // 三级权限管理：校级 admin → 部门管理者 dept → 青年教师 teacher
    // 规则：只有校级管理员能设置下面两级账号的角色与启停状态；
    //       校级账号本身不在页面管理范围（只能走种子数据维护）
    // ============================================================

    @Override
    @CacheEvict(cacheNames = "dept", allEntries = true) // 角色变化会影响部门管理员展示，部门缓存一起失效
    public void updateRole(String operatorId, String targetUserId, String role) {
        // 1. 权限校验：操作人必须是校级管理员（三级权限的第一级规则）
        requireAdmin(operatorId);
        // 2. 目标账号必须存在且属于下面两级（校级账号不可被页面修改）
        User target = requireLowerAccount(targetUserId);
        // 3. 新角色只能是 dept / teacher，防止把下面账号提成校级
        if (role == null || !CREATABLE_ROLES.contains(role)) {
            throw new IllegalArgumentException("角色必须是 teacher/dept/hr 之一（校级账号不可通过页面设置）");
        }
        // 4. 角色没变化就不落库，减少无意义的写操作
        if (Objects.equals(target.getRole(), role)) {
            throw new IllegalArgumentException("该账号已是目标角色，无需修改");
        }
        target.setRole(role);
        userMapper.updateById(target);
    }

    @Override
    public void updateStatus(String operatorId, String targetUserId, Integer status) {
        // 1. 权限校验：操作人必须是校级管理员
        requireAdmin(operatorId);
        // 2. 目标账号必须存在且属于下面两级
        User target = requireLowerAccount(targetUserId);
        // 3. 状态只能是 0（停用）/ 1（正常）
        if (status == null || (status != 0 && status != 1)) {
            throw new IllegalArgumentException("账号状态只能为 1（正常）或 0（停用）");
        }
        // 4. 状态没变化不落库
        if (Objects.equals(target.getStatus(), status)) {
            throw new IllegalArgumentException("该账号已是目标状态，无需修改");
        }
        target.setStatus(status);
        userMapper.updateById(target);
    }

    @Override
    public void changePassword(String userId, String oldPassword, String newPassword) {
        if (isBlank(userId)) {
            throw new IllegalArgumentException("登录已失效，请重新登录");
        }
        if (isBlank(oldPassword) || isBlank(newPassword)) {
            throw new IllegalArgumentException("原密码与新密码均为必填项");
        }
        if (newPassword.trim().length() < 6) {
            throw new IllegalArgumentException("新密码不能少于 6 位");
        }
        if (oldPassword.equals(newPassword)) {
            throw new IllegalArgumentException("新密码不能与原密码相同");
        }
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, userId));
        if (user == null) {
            throw new IllegalArgumentException("账号不存在，请重新登录");
        }
        // 与登录保持一致：演示项目明文比对；生产环境应改为 BCrypt
        if (!Objects.equals(user.getPassword(), oldPassword)) {
            throw new IllegalArgumentException("原密码不正确");
        }
        user.setPassword(newPassword.trim());
        userMapper.updateById(user);
    }

    /** 校验操作人是校级管理员：不存在或角色不是 admin 一律拒绝 */    private User requireAdmin(String operatorId) {
        if (isBlank(operatorId)) {
            throw new IllegalArgumentException("缺少操作人信息，请重新登录后再操作");
        }
        User operator = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, operatorId));
        if (operator == null || !"admin".equals(operator.getRole())) {
            throw new ForbiddenException("仅校级管理员可设置下级账号权限");
        }
        return operator;
    }

    /** 校验目标账号存在且属于下面两级（校级账号不在页面管理范围） */
    private User requireLowerAccount(String targetUserId) {
        if (isBlank(targetUserId)) {
            throw new IllegalArgumentException("请指定要修改的账号工号");
        }
        User target = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, targetUserId));
        if (target == null) {
            throw new IllegalArgumentException("账号不存在，请检查工号");
        }
        if ("admin".equals(target.getRole())) {
            throw new IllegalArgumentException("校级管理员账号不在此管理范围");
        }
        return target;
    }
}
