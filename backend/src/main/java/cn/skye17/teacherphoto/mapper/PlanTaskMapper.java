// @author skye17
// 计划任务数据访问层：继承 BaseMapper 即自动获得 selectList 等基础方法
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.PlanTask;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PlanTaskMapper extends BaseMapper<PlanTask> {
}
