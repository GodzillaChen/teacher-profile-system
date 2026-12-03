// @author skye17
// 评分数据访问层：继承 BaseMapper 即自动获得 selectList / insert 等基础方法，无需写 SQL
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.Score;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ScoreMapper extends BaseMapper<Score> {
}
