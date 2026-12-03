// @author skye17
// 能力评价维度实体：与 t_dimension 表字段一一对应
// 五个维度（教学实绩/科研产出/教研发展/专业成长/师德师风）是全站图表、表格、报告的公共配置，
// 存数据库后，调整维度名称只需改表，前端所有页面下次进入自动生效
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("t_dimension")
public class Dimension {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 维度名称，如"教学实绩" */
    private String name;

    /** 排序号（越小越靠前），保证前端雷达图/表格的维度顺序稳定 */
    private Integer sort;
}
