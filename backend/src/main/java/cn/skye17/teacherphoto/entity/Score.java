// @author skye17
// 教师能力评分实体：与 t_score 表一一对应（每人每学期每维度一条）
// 用途：教师画像页的五维雷达图、能力标签、AI 智能点评的取数来源
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_score")
public class Score {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教师工号（对应 t_teacher.emp_no） */
    private String empNo;

    /** 维度名称（对应 t_dimension.name，如"教学实绩"） */
    private String dimName;

    /** 得分 0~100；数据库为 DECIMAL(5,1)，用 BigDecimal 保持精度 */
    private BigDecimal score;

    /** 评价周期（学年-学期），如 2025-2026-2 */
    private String period;

    /** 是否手工评分：0 规则计算（查询时会被业务数据实时覆盖）/ 1 管理端手工录入（覆盖逻辑跳过） */
    private Integer manual;

    /** 创建时间（数据库默认值） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;
}
