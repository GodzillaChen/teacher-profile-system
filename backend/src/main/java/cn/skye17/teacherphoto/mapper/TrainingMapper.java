// @author skye17
// 培训记录数据访问层：继承 BaseMapper 即自动获得 selectList 等基础方法
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.Training;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TrainingMapper extends BaseMapper<Training> {
}
