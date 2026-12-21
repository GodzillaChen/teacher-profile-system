// @author skye17
// 接口层：教师计划任务（查询 + 教师自助增删改）
//   GET    /api/plan-tasks/emp-no/{empNo}  查询某位教师的年度任务清单
//   POST   /api/plan-tasks                 新增任务（JSON 请求体）
//   PUT    /api/plan-tasks/{id}            修改任务（名称/计划完成时间/状态）
//   DELETE /api/plan-tasks/{id}            删除自己的任务
// 写操作 empNo 强制取当前登录账号，不采信请求体/参数里的工号
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.PlanTask;
import cn.skye17.teacherphoto.service.PlanTaskService;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/plan-tasks")
@RequiredArgsConstructor
public class PlanTaskController {

    private final PlanTaskService planTaskService;
    private final PermissionGuard permissionGuard;

    /**
     * 查询教师的计划任务
     * 示例：GET /api/plan-tasks/emp-no/T001
     */
    @GetMapping("/emp-no/{empNo}")
    public Result<List<PlanTask>> list(@PathVariable String empNo) {
        // 成长任务属部门培养职责：hr 的 plan:* 为 NONE，直接 403
        permissionGuard.assertTeacher(Permission.PLAN_READ, empNo);
        return Result.ok(planTaskService.listByEmpNo(empNo));
    }

    /**
     * 新增计划任务（教师自助填写：名称 + 计划完成时间 + 状态）
     * 示例请求体：{ "title": "参加教学能力大赛", "deadline": "2026-06-30", "status": "未开始" }
     */
    @PostMapping
    public Result<Void> add(@RequestBody PlanTask task) {
        task.setEmpNo(AuthContext.requireEmpNo());
        planTaskService.addTask(task);
        return Result.ok(null);
    }

    /**
     * 修改计划任务（只能改自己的任务，后端按登录账号 empNo 校验归属）
     * 示例请求体：{ "title": "参加教学能力大赛", "deadline": "2026-07-15", "status": "进行中" }
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody PlanTask task) {
        task.setEmpNo(AuthContext.requireEmpNo());
        planTaskService.updateTask(id, task);
        return Result.ok(null);
    }

    /**
     * 删除计划任务（只能删自己的任务）
     * 示例：DELETE /api/plan-tasks/3
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        planTaskService.deleteTask(id, AuthContext.requireEmpNo());
        return Result.ok(null);
    }
}
