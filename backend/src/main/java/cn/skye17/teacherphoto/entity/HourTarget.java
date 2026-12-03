// @author skye17
// 年度学时目标实体：与 t_hour_target 表一一对应（每位教师每年每个学时分类一条目标）
// 用途：画像页「学时汇总」的年度目标 / 完成率，以及各分类学时进度条的分母
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_hour_target")
public class HourTarget {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教师工号（对应 t_teacher.emp_no） */
    private String empNo;

    /** 年度，如 2026 */
    private Integer year;

    /** 学时分类，取值与 t_training.category 一致 */
    private String category;

    /** 该分类年度目标学时 */
    private BigDecimal targetHours;

    /** 创建时间（数据库默认值） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;
}
