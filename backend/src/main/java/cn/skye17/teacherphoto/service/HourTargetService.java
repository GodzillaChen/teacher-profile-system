// @author skye17
// 年度学时目标业务层：按教师 + 年度查询与维护
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.HourTarget;

import java.util.List;

public interface HourTargetService {

    /** 查询某教师某年度（year 为空 = 全部年度）的学时目标 */
    List<HourTarget> listByEmpNo(String empNo, Integer year);

    /** 新增学时目标（同一教师同一年度同一分类只能有一条） */
    void add(HourTarget target);

    /** 修改学时目标 */
    void update(Long id, HourTarget target);

    /** 删除学时目标 */
    void delete(Long id);
}
