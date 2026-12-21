// @author skye17
// 系统账号实体：与 t_user 表字段一一对应（驼峰自动映射下划线，如 userId -> user_id）
// 用途：登录校验（/api/auth/login）+ 账号管理（/api/users）
// 与 Teacher 的关系：teacher 角色的账号通过 empNo 关联 t_teacher.emp_no，
// 拿到教师档案；管理类账号（admin/dept）empNo 为 NULL
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data // Lombok：自动生成所有字段的 getter/setter/toString
@TableName("t_user") // 显式指定表名（类名 User 默认会映射成 user 表，MySQL 里 user 是特殊词，统一显式声明）
public class User {

    /** 主键，自增：新增时不用传，数据库自动分配 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录工号（业务主键，全局唯一，如 admin / teacher01） */
    private String userId;

    /** 登录密码（教学演示为明文；生产环境必须加密存储，如 BCrypt） */
    private String password;

    /** 姓名（登录后显示在右上角） */
    private String name;

    /** 所属部门 */
    private String dept;

    /** 角色：teacher 青年教师 / dept 部门管理者 / hr 人事管理员 / admin 校级管理者（决定登录后加载哪套菜单） */
    private String role;

    /** 关联教师工号 t_teacher.emp_no（管理账号为 null） */
    private String empNo;

    /** 账号状态 1正常 0停用（停用后不允许登录） */
    private Integer status;

    /** 创建时间（数据库默认值自动填充，实体里只读） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;

    /**
     * 权限清单 [{code, scope}]：登录接口按角色矩阵下发，前端据此渲染菜单与按钮
     * 非表字段，其它接口不返回
     */
    @TableField(exist = false)
    private List<Map<String, String>> permissions;
}
