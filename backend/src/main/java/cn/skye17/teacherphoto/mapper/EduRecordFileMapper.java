// @author skye17
// 继续教育记录附件数据访问层：基础 CRUD 由 MyBatis-Plus 提供
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.EduRecordFile;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface EduRecordFileMapper extends BaseMapper<EduRecordFile> {
}
