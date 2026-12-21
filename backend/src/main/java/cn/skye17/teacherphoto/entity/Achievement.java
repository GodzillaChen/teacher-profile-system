// @author skye17
// 教科研成果实体：与 t_achievement 表一一对应
// 用途：教师端「教科研」填报 + 部门/校级审核
// 分类体系：大类 category（教学成果/科研成果/教研成果）→ 分类 type（课题/论文/专利/竞赛/精品课/其他）
//           细分 subType（课题：校级/区级/市级/省级/国家级课题；竞赛：个人竞赛/带学生竞赛；其余为空）
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName("t_achievement")
public class Achievement {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教师工号（对应 t_teacher.emp_no，填报时校验必须存在） */
    private String empNo;

    /** 大类：教学成果/科研成果/教研成果 */
    private String category;

    /** 分类：课题/论文/专利/竞赛/精品课/其他 */
    private String type;

    /** 细分：课题→校级课题/区级课题/市级课题/省级课题/国家级课题；竞赛→个人竞赛/带学生竞赛；其余分类为空 */
    private String subType;

    /** 成果名称（必填） */
    private String title;

    /** 成果内容（选填，较长文字） */
    private String content;

    /** 获得时间（年月字符串，如 2026-03） */
    private String achieveDate;

    /** 状态：待审核/已审核/已驳回（待审核、已驳回可编辑删除；已审核锁定，只读） */
    private String status;

    /** 审核意见：驳回时填写原因，教师修改后重新提交会清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String auditRemark;

    /** 最近一次审核人登录工号（历史数据为 NULL，前端显示「历史审核」） */
    private String auditBy;

    /** 最近一次审核人角色 hr/admin */
    private String auditByRole;

    /** 最近一次审核时间 */
    private LocalDateTime auditTime;

    /** 创建时间（数据库默认值） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;

    /** 教师姓名（非表字段：审核列表 join t_teacher 查出，用于展示） */
    @TableField(exist = false)
    private String teacherName;

    /** 所属部门（非表字段：审核列表 join t_teacher 查出，部门端按它过滤） */
    @TableField(exist = false)
    private String dept;

    /** 附件数量（非表字段：列表展示用，由服务层批量统计后填充） */
    @TableField(exist = false)
    private Integer fileCount;
}
