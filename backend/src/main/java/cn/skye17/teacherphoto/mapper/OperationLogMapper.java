// @author skye17
// 操作日志数据访问层：基础 CRUD 由 MyBatis-Plus BaseMapper 提供
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.OperationLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLog> {
}
