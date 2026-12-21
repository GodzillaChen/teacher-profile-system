// @author skye17
// 继续教育记录实体：教师手动上报（不同学习平台无法自动同步），提交 PDF 凭证后由部门管理者（二级权限）审批
// 表：t_edu_record；附件表：t_edu_record_file
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_edu_record")
public class EduRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教师工号 */
    private String empNo;

    /** 学习内容 */
    private String content;

    /** 平台 / 单位 / 机构 */
    private String platform;

    /** 学时 */
    private BigDecimal hours;

    /** 学时性质：公共 / 专业 */
    private String hourType;

    /** 学习方式：线上 / 线下 */
    private String mode;

    /** 审核状态：待审核 / 已审核 / 已驳回 */
    private String status;

    /** 审核意见：驳回原因（教师修改后重新提交会清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String auditRemark;

    /** 最近一次审核人登录工号（历史数据为 NULL，前端显示「历史审核」） */
    private String auditBy;

    /** 最近一次审核人角色 hr/admin */
    private String auditByRole;

    /** 最近一次审核时间 */
    private LocalDateTime auditTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    // ---------- 非表字段（联查/统计用） ----------
    @TableField(exist = false)
    private String teacherName;

    @TableField(exist = false)
    private String dept;

    @TableField(exist = false)
    private Integer fileCount;
}
