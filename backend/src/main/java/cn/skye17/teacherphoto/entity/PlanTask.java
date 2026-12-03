// @author skye17
// 计划任务实体：与 t_plan_task 表一一对应（教师年度继续教育任务清单）
// 用途：画像页「计划任务」页签
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_plan_task")
public class PlanTask {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教师工号（对应 t_teacher.emp_no） */
    private String empNo;

    /** 任务名称 */
    private String title;

    /** 截止时间（接口按它升序输出，先到期的排前面） */
    private LocalDate deadline;

    /** 状态：已完成/进行中/未开始 */
    private String status;

    /** 创建时间（数据库默认值） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;
}
