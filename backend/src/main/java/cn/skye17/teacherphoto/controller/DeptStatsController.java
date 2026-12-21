// @author skye17
// 部门统计接口：部门端大盘/预警/短板/导出四个页面共用的聚合数据
//
// 已实现接口：
//   GET /api/dept/stats?dept=智能控制与应用   按部门返回聚合统计（带 Redis 缓存）
//   GET /api/dept/rank/emp-no/T001            某教师的全校 / 部门排名（教师端个人总览）
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.dto.DeptStatsDTO;
import cn.skye17.teacherphoto.service.DeptStatsService;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/dept")
@RequiredArgsConstructor
public class DeptStatsController {

    private final DeptStatsService deptStatsService;
    private final PermissionGuard permissionGuard;

    /**
     * 部门统计聚合：教师数、五维平均（本部门 vs 全校）、等级分布、预警清单、教师明细
     * 权限：仅校级 / 部门管理者；部门管理者强制本部门，校级可按 dept 过滤或查全校
     * 示例：GET /api/dept/stats?dept=智能控制与应用
     */
    @GetMapping("/stats")
    public Result<DeptStatsDTO> stats(@RequestParam(required = false) String dept) {
        return Result.ok(deptStatsService.stats(
                permissionGuard.scopeDept(Permission.DASHBOARD_READ, dept)));
    }

    /**
     * 教师个人排名：只返回本人的名次与基数，不下发全校明细
     * 示例：GET /api/dept/rank/emp-no/T001
     */
    @GetMapping("/rank/emp-no/{empNo}")
    public Result<Map<String, Object>> rank(@PathVariable String empNo) {
        permissionGuard.assertTeacher(Permission.DASHBOARD_READ, empNo);
        return Result.ok(deptStatsService.rank(empNo));
    }
}
