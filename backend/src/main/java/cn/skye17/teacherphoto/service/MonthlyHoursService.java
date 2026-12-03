// @author skye17
// 课时汇总业务接口：查询教师每月课时 + Excel 批量导入
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.dto.MonthlyHoursDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface MonthlyHoursService {

    /** 查询某教师某年度的每月课时与预警 */
    MonthlyHoursDTO getByEmpNo(String empNo, Integer year);

    /**
     * Excel 导入每月课时（模板：工号 + 1月~12月）
     * 权限：校级可导入全校；部门管理者只能导入本部门教师
     * @return 导入结果统计（行数、人数）
     */
    Map<String, Object> importExcel(MultipartFile file, String operatorId, Integer year);

    /** 生成导入模板（xlsx） */
    byte[] buildTemplate();
}
