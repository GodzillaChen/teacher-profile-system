// @author skye17
// 成长分析业务层接口：教师个人纵向成长 / 全校按入职年份横向对比
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.dto.EmpGrowthDTO;
import cn.skye17.teacherphoto.dto.EmployYearGrowthDTO;

public interface GrowthService {

    /** 教师个人成长：本人综合分逐期趋势 + 全校 / 同入职年份对比 + 各维度环比 */
    EmpGrowthDTO empGrowth(String empNo);

    /** 全校横向对比：按入职年份分组的最新一期综合平均分与各维度平均分 */
    EmployYearGrowthDTO employYearGrowth();
}
