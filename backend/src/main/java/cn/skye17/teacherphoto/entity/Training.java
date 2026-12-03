// @author skye17
// 教师培训记录实体：与 t_training 表一一对应（一次培训/课程/实践一条记录）
// 用途：画像页「培训数据」「成长轨迹」「学时汇总」「学时分类汇总」四个页签的取数来源
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_training")
public class Training {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 教师工号（对应 t_teacher.emp_no） */
    private String empNo;

    /** 培训/课程/实践名称 */
    private String title;

    /** 学时分类：师德师风/教学能力/企业实践/教研科研/其他（饼图按它分组） */
    private String category;

    /** 参与形式：培训/课程/实践（"完成培训""完成课程"两个指标按它计数） */
    private String trainType;

    /** 完成（或开始）日期 */
    private LocalDate trainDate;

    /** 获得学时；数据库为 DECIMAL(5,1)，用 BigDecimal 保持精度 */
    private BigDecimal hours;

    /** 获得学分（一般等于学时/10） */
    private BigDecimal credit;

    /** 状态：已完成/进行中（统计学时只算已完成） */
    private String status;

    /** 创建时间（数据库默认值） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;
}
