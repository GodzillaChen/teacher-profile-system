// @author skye17
// 业务层接口：评价维度查询（全站雷达图/对比图/报告共用的维度配置）
package cn.skye17.teacherphoto.service;

import java.util.List;

public interface DimensionService {

    /**
     * 查询全部维度名称（按 sort 升序）
     * @return 维度名称数组，如 ["教学实绩", "科研产出", "教研发展", "专业成长", "师德师风"]
     */
    List<String> listNames();
}
