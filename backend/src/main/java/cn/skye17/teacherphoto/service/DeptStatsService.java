// @author skye17
// 业务层接口：部门统计聚合（部门端大盘/预警/短板/导出四个页面的数据源）
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.dto.DeptStatsDTO;

import java.util.Map;

public interface DeptStatsService {

    /**
     * 按部门聚合统计：教师数、五维平均（本部门 vs 全校）、等级分布、预警清单、教师明细
     * @param dept 部门名称（如"智能控制与应用"）
     * @return 聚合结果（前端各页面各取所需）
     * @throws IllegalArgumentException 部门参数为空时抛出
     */
    DeptStatsDTO stats(String dept);

    /**
     * 某教师的全校 / 部门排名（教师端个人总览使用，避免把全校明细暴露给教师）
     * @param empNo 教师工号
     * @return { empNo, school: {rank,total}, dept: {rank,total,name} }
     */
    Map<String, Object> rank(String empNo);
}
