// @author skye17
// 业务层接口：部门字典——查询、新增、改名、删除
// 部门名称是全站下拉框/图表的公共配置，改名时同步更新教师档案与账号的部门字段
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.Dept;

import java.util.List;

public interface DeptService {

    /**
     * 查询全部部门名称（按 sort 升序）：所有页面部门下拉框的数据源
     * @return 部门名称列表，如 ["智能控制与应用", "先进装备制造", ...]
     */
    List<String> listNames();

    /**
     * 查询全部部门（含主键，按 sort 升序）：部门管理页列表数据源
     * @return 部门列表
     */
    List<Dept> listAll();

    /**
     * 新增部门（仅校级管理员可操作）
     * @param name       新部门名称
     * @param operatorId 操作人工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级 / 名称为空 / 名称已存在时抛出
     */
    void add(String name, String operatorId);

    /**
     * 部门改名（仅校级管理员可操作）：
     * 同步更新 t_dept 本身以及 t_teacher.dept、t_user.dept 两处引用，保证口径一致
     * @param id         部门主键
     * @param newName    新名称
     * @param operatorId 操作人工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级 / 部门不存在 / 新名称已存在时抛出
     */
    void rename(Long id, String newName, String operatorId);

    /**
     * 删除部门（仅校级管理员可操作）：
     * 若还有教师档案或账号引用该部门，拒绝删除并提示先转移人员
     * @param id         部门主键
     * @param operatorId 操作人工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级 / 部门不存在 / 仍被引用时抛出
     */
    void delete(Long id, String operatorId);

    /**
     * 设置部门管理员（仅校级管理员可操作）：
     * 目标账号角色改为 dept 并绑定该部门；该部门原管理员（若有）自动降级为普通教师。
     * 一个账号只能管理一个部门，被设为新部门管理员后自动与原部门解绑
     * @param deptId     部门主键
     * @param userId     目标账号登录工号（必须已存在，且不是校级账号）
     * @param operatorId 操作人工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级 / 部门不存在 / 账号不存在或为校级时抛出
     */
    void setManager(Long deptId, String userId, String operatorId);
}
