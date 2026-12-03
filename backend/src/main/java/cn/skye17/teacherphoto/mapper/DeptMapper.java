// @author skye17
// 数据层接口：部门字典表的单表查询（与 TeacherMapper 同一套约定）
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.Dept;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DeptMapper extends BaseMapper<Dept> {
    // 查询/新增/更新/删除都由 BaseMapper 提供，无需自定义 SQL
}
