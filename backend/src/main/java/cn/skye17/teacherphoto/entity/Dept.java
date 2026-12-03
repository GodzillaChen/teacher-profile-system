// @author skye17
// 部门字典实体：与 t_dept 表字段一一对应
// 部门名称由管理端「部门管理」页面动态维护（新增/改名/删除），
// 教师档案 t_teacher.dept 与账号 t_user.dept 只是引用这里的名称（字符串），
// 因此改名时后端会同步更新两处引用，保证下拉筛选、统计口径一致
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_dept")
public class Dept {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 部门名称（全校唯一，如"智能控制与应用"） */
    private String name;

    /** 排序号（越小越靠前），页面下拉与部门管理列表按此排序 */
    private Integer sort;

    /** 创建时间（数据库默认值自动填充，实体里只读） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;

    /** 部门管理员登录工号（非表字段：查询时按 role=dept 且 dept=本部门 反查 t_user 填充，列表展示用） */
    @TableField(exist = false)
    private String managerUserId;

    /** 部门管理员姓名（非表字段，同上） */
    @TableField(exist = false)
    private String managerName;
}
