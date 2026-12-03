// @author skye17
// 每月课时数据访问层
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.MonthlyHours;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MonthlyHoursMapper extends BaseMapper<MonthlyHours> {
}
