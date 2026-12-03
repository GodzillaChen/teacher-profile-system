// @author skye17
// 数据层接口：继承 MyBatis-Plus 的 BaseMapper 后，
// 单表 CRUD（insert/selectById/selectPage/update/delete）全部自动拥有，一行 SQL 都不用写
// 注意：接口上加 @Mapper（或启动类加 @MapperScan）后，MyBatis 会在运行时生成实现类注入 Spring 容器
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.Teacher;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TeacherMapper extends BaseMapper<Teacher> {
    // 无需写任何方法：insert、selectPage、selectById 等都来自 BaseMapper
    // 以后遇到多表关联等复杂查询，才需要在这里加方法并写 SQL（XML 或注解）
}
