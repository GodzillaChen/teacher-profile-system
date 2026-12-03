// @author skye17
// 数据层接口：继承 MyBatis-Plus 的 BaseMapper 后单表 CRUD 自动拥有（与 TeacherMapper 同一套约定）
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    // 登录查询、账号列表、新增账号都用 BaseMapper 自带方法即可
}
