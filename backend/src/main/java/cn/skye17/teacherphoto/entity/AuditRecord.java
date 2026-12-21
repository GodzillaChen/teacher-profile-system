// @author skye17
// 审核流水实体：与 t_audit_record 一一对应
// 业务表只存"最近一次审核人"，完整历史（含驳回→重提→再驳回）由本流水表承担
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_audit_record")
public class AuditRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务类型：achievement / edu_record */
    private String bizType;

    /** 业务主键 */
    private Long bizId;

    /** 数据所属教师工号（按人追溯用） */
    private String empNo;

    /** 动作：APPROVE / REJECT */
    private String action;

    /** 动作前状态 */
    private String fromStatus;

    /** 动作后状态 */
    private String toStatus;

    /** 审核人登录工号 */
    private String auditorId;

    /** 审核人姓名（快照） */
    private String auditorName;

    /** 审核人角色 hr/admin（快照） */
    private String auditorRole;

    /** 审核人当时部门（快照） */
    private String auditorDept;

    /** 审核意见 / 驳回原因 */
    private String remark;

    private LocalDateTime createTime;
}
