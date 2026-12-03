// @author skye17
// 教科研成果附件数据访问层：基础 CRUD 由 BaseMapper 提供
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.AchievementFile;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AchievementFileMapper extends BaseMapper<AchievementFile> {
}
