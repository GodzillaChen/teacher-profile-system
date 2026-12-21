// @author skye17
// 成长分析接口：
//   GET /api/growth/emp-no/{empNo}   教师个人成长（纵向趋势 + 全校/同入职年份对比）
//   GET /api/growth/employ-years     全校横向对比（按入职年份分组）
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.dto.EmpGrowthDTO;
import cn.skye17.teacherphoto.dto.EmployYearGrowthDTO;
import cn.skye17.teacherphoto.service.GrowthService;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/growth")
@RequiredArgsConstructor
public class GrowthController {

    private final GrowthService growthService;
    private final PermissionGuard permissionGuard;

    @GetMapping("/emp-no/{empNo}")
    public Result<EmpGrowthDTO> empGrowth(@PathVariable String empNo) {
        permissionGuard.assertTeacher(Permission.DASHBOARD_READ, empNo);
        return Result.ok(growthService.empGrowth(empNo));
    }

    @GetMapping("/employ-years")
    public Result<EmployYearGrowthDTO> employYearGrowth() {
        // 全校横向对比：仅管理端（ALL / DEPT），教师(本人范围)不可查看全校分布
        permissionGuard.requireManager(Permission.DASHBOARD_READ);
        return Result.ok(growthService.employYearGrowth());
    }
}
