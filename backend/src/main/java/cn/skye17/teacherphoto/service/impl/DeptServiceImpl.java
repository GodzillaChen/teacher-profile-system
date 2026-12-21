// @author skye17
// 业务层实现：部门字典的增删改查
// 设计要点：
//   1. 查询走 Redis 缓存（缓存名 dept，1 小时过期）：部门列表全站下拉框都依赖，属热点配置数据；
//   2. 写操作（新增/改名/删除）@CacheEvict 清空缓存，保证下次查询立刻看到最新部门；
//   3. 改名是"字典 + 引用"两处联动更新，放同一个事务里，要么全改要么全不改，
//      避免出现"字典改了但教师档案还是旧部门"的半成品状态；
//   4. 删除前先数引用，还有教师/账号挂着就拒绝，防止部门被删后数据变孤儿。
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.entity.Dept;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.DeptMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.DeptService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class DeptServiceImpl implements DeptService {

    private final DeptMapper deptMapper;
    private final TeacherMapper teacherMapper; // 改名/删除时要联动教师档案的 dept 字段
    private final UserMapper userMapper;       // 改名/删除时要联动系统账号的 dept 字段

    @Override
    @Cacheable(cacheNames = "dept", key = "'names'")
    public List<String> listNames() {
        return listAll().stream().map(Dept::getName).toList();
    }

    @Override
    @Cacheable(cacheNames = "dept", key = "'all'")
    public List<Dept> listAll() {
        // 按 sort 升序：下拉框与部门管理页的展示顺序稳定
        List<Dept> depts = deptMapper.selectList(
                new LambdaQueryWrapper<Dept>().orderByAsc(Dept::getSort));
        // 填充每个部门的部门管理员（role=dept 且 dept=部门名的账号，同一部门取最早创建的一个）
        depts.forEach(d -> {
            User manager = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getRole, "dept")
                    .eq(User::getDept, d.getName())
                    .orderByAsc(User::getId)
                    .last("LIMIT 1"));
            if (manager != null) {
                d.setManagerUserId(manager.getUserId());
                d.setManagerName(manager.getName());
            }
        });
        return depts;
    }

    @Override
    @CacheEvict(cacheNames = "dept", allEntries = true) // 部门集合变化，整个缓存名全部失效
    public void add(String name, String operatorId) {
        requireAdmin(operatorId);
        // 1. 名称必填且去首尾空格，防止存进 "  部门" 这类脏数据
        String deptName = trim(name);
        if (deptName.isEmpty()) {
            throw new IllegalArgumentException("部门名称不能为空");
        }
        // 2. 友好查重（唯一索引兜底：并发下撞了索引会抛 DuplicateKeyException 由全局异常转 500，
        //    教学场景账号并发低，先查后插 + 唯一索引双保险已足够）
        if (existsByName(deptName)) {
            throw new IllegalArgumentException("部门「" + deptName + "」已存在，请勿重复添加");
        }
        // 3. 排序号取当前最大值 +1：新部门自动排在最后
        Dept last = deptMapper.selectOne(
                new LambdaQueryWrapper<Dept>().orderByDesc(Dept::getSort).last("LIMIT 1"));
        Dept dept = new Dept();
        dept.setName(deptName);
        dept.setSort(last == null || last.getSort() == null ? 1 : last.getSort() + 1);
        deptMapper.insert(dept);
    }

    @Override
    @Transactional // 字典 + 教师 + 账号三处更新要么全部成功、要么全部回滚
    // 部门改名会同步教师档案，因此教师详情缓存、五维评分与部门统计缓存都要失效
    @CacheEvict(cacheNames = {"dept", "teacher", "score", "deptStats"}, allEntries = true)
    public void rename(Long id, String newName, String operatorId) {
        requireAdmin(operatorId);
        String deptName = trim(newName);
        if (deptName.isEmpty()) {
            throw new IllegalArgumentException("部门名称不能为空");
        }
        // 1. 原部门必须存在
        Dept dept = deptMapper.selectById(id);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在，可能已被删除");
        }
        String oldName = dept.getName();
        // 2. 名称没变就不落库
        if (Objects.equals(oldName, deptName)) {
            throw new IllegalArgumentException("新名称与原名称相同，无需修改");
        }
        // 3. 新名称不能和别的部门撞名（唯一索引兜底）
        if (existsByName(deptName)) {
            throw new IllegalArgumentException("部门「" + deptName + "」已存在，请换个名称");
        }
        // 4. 三处联动：先改字典，再同步教师档案与账号的引用
        dept.setName(deptName);
        deptMapper.updateById(dept);
        teacherMapper.update(null, new LambdaUpdateWrapper<Teacher>()
                .eq(Teacher::getDept, oldName).set(Teacher::getDept, deptName));
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getDept, oldName).set(User::getDept, deptName));
    }

    @Override
    @CacheEvict(cacheNames = {"dept", "deptStats"}, allEntries = true)
    public void delete(Long id, String operatorId) {
        requireAdmin(operatorId);
        Dept dept = deptMapper.selectById(id);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在，可能已被删除");
        }
        // 1. 数引用：还有教师档案或账号挂在这个部门就拒绝删除
        Long teacherCount = teacherMapper.selectCount(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getDept, dept.getName()));
        Long userCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getDept, dept.getName()));
        if ((teacherCount != null && teacherCount > 0) || (userCount != null && userCount > 0)) {
            throw new IllegalArgumentException(
                    "部门「" + dept.getName() + "」下还有 " + teacherCount + " 位教师、"
                            + userCount + " 个账号，请先转移人员再删除");
        }
        // 2. 无引用才允许删除
        deptMapper.deleteById(id);
    }

    /** 校验操作人是校级管理员（与用户权限管理同一套规则） */
    private void requireAdmin(String operatorId) {
        if (Objects.isNull(operatorId) || operatorId.isBlank()) {
            throw new IllegalArgumentException("缺少操作人信息，请重新登录后再操作");
        }
        User operator = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, operatorId));
        if (operator == null || !"admin".equals(operator.getRole())) {
            throw new ForbiddenException("仅校级管理员可管理部门");
        }
    }

    @Override
    @Transactional // 原管理员降级 + 新管理员绑定要么全成功、要么全回滚
    @CacheEvict(cacheNames = "dept", allEntries = true)
    public void setManager(Long deptId, String userId, String operatorId) {
        requireAdmin(operatorId);
        // 1. 部门必须存在
        Dept dept = deptMapper.selectById(deptId);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在，可能已被删除");
        }
        // 2. 目标账号必须存在且不是校级账号（校级不能兼任部门管理员）
        if (Objects.isNull(userId) || userId.isBlank()) {
            throw new IllegalArgumentException("请输入管理员账号工号");
        }
        User target = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, userId));
        if (target == null) {
            throw new IllegalArgumentException("账号 " + userId + " 不存在，请先在「账号与权限」页签创建");
        }
        if ("admin".equals(target.getRole())) {
            throw new IllegalArgumentException("校级管理员不能被设为部门管理员");
        }
        // 人事管理员同时具备全校审核权，再叠加部门数据维护会让范围语义混乱，显式拒绝
        if ("hr".equals(target.getRole())) {
            throw new IllegalArgumentException("人事管理员不能被设为部门管理员");
        }
        // 3. 已是该部门管理员则无需操作
        if ("dept".equals(target.getRole()) && Objects.equals(target.getDept(), dept.getName())) {
            throw new IllegalArgumentException("该账号已是「" + dept.getName() + "」的部门管理员");
        }
        // 4. 该部门现任管理员（若有）自动降级为普通教师（保留原部门，成为该部门普通账号）
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getRole, "dept")
                .eq(User::getDept, dept.getName())
                .set(User::getRole, "teacher"));
        // 5. 目标账号升为部门管理员并绑定该部门（同时自动与原部门解绑）
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getUserId, userId)
                .set(User::getRole, "dept")
                .set(User::getDept, dept.getName()));
    }

    /** 名称是否已存在（唯一索引兜底前的友好查重） */
    private boolean existsByName(String name) {
        Long count = deptMapper.selectCount(
                new LambdaQueryWrapper<Dept>().eq(Dept::getName, name));
        return count != null && count > 0;
    }

    /** 去首尾空格；null 转空串，让后续校验统一处理 */
    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
