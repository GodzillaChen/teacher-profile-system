// @author skye17
// 数据层接口：评价维度表的单表查询（与 TeacherMapper 同一套约定）
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.Dimension;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DimensionMapper extends BaseMapper<Dimension> {
    // 只需要"按 sort 排序查全部"，BaseMapper 的 selectList + 条件构造器即可
}
