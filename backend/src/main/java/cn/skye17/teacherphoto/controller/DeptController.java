// @author skye17
// 部门字典接口：查询 + 管理（新增/改名/删除）
//
// 已实现接口：
//   GET    /api/depts          查询全部部门（含主键，部门管理页列表）
//   GET    /api/depts/names    查询部门名称数组（全站下拉框数据源，带 Redis 缓存）
//   POST   /api/depts          新增部门（仅校级管理员）
//   PUT    /api/depts/{id}     部门改名（同步更新教师档案与账号，仅校级管理员）
//   DELETE /api/depts/{id}     删除部门（仍有引用时拒绝，仅校级管理员）
// 操作人身份统一取自登录态 AuthContext，请求体里的 operatorId 不再使用
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.Dept;
import cn.skye17.teacherphoto.service.DeptService;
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
import java.util.Map;

@RestController
@RequestMapping("/api/depts")
@RequiredArgsConstructor
public class DeptController {

    private final DeptService deptService;

    /** 查询全部部门（含主键）：部门管理页列表 */
    @GetMapping
    public Result<List<Dept>> list() {
        return Result.ok(deptService.listAll());
    }

    /** 查询部门名称数组：全站下拉框/图表数据源 */
    @GetMapping("/names")
    public Result<List<String>> names() {
        return Result.ok(deptService.listNames());
    }

    /**
     * 新增部门（仅校级管理员）
     * 示例请求体：{ "name": "新部门" }
     */
    @PostMapping
    public Result<Void> add(@RequestBody Map<String, String> body) {
        deptService.add(body.get("name"), AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 部门改名（仅校级管理员；自动同步教师档案与账号里的部门字段）
     * 示例请求体：{ "name": "先进装备制造" }
     */
    @PutMapping("/{id}")
    public Result<Void> rename(@PathVariable Long id, @RequestBody Map<String, String> body) {
        deptService.rename(id, body.get("name"), AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 删除部门（仅校级管理员；仍有教师/账号引用时拒绝）
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        deptService.delete(id, AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 设置部门管理员（仅校级管理员；该部门原管理员自动降级为普通教师）
     * 示例请求体：{ "userId": "dept01" }
     */
    @PutMapping("/{id}/manager")
    public Result<Void> setManager(@PathVariable Long id, @RequestBody Map<String, String> body) {
        deptService.setManager(id, body.get("userId"), AuthContext.getUserId());
        return Result.ok(null);
    }
}
