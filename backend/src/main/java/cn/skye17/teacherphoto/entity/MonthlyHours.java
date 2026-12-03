// @author skye17
// 每月课时实体：一位教师每个自然月一条，年度累计用于课时预警
// 预警规则：专任教师年度累计 < 200 课时预警；兼课教师 < 60 课时预警
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_monthly_hours")
public class MonthlyHours {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String empNo;

    /** 年份 */
    private Integer year;

    /** 月份 1~12 */
    private Integer month;

    /** 当月课时 */
    private BigDecimal hours;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
