// @author skye17
// 账号管理接口：查询全部账号 + 新增账号 + 权限管理（改角色/启停）
//
// 已实现接口：
//   GET  /api/users               查询全部账号（脱敏，不含密码）
//   POST /api/users                新增账号（仅校级管理员）
//   PUT  /api/users/{userId}/role    修改账号角色（仅校级管理员；目标仅限下面两级）
//   PUT  /api/users/{userId}/status  启用/停用账号（仅校级管理员）
// 操作人身份统一取自登录态 AuthContext，请求体里的 operatorId 不再使用
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.service.UserService;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /** 查询全部账号：账号管理页表格数据源（仅校级管理员，数据量小不做分页） */
    @GetMapping
    public Result<List<User>> list() {
        return Result.ok(userService.listAll(AuthContext.getUserId()));
    }

    /**
     * 新增账号（仅校级管理员）
     * 示例：POST /api/users
     */
    @PostMapping
    public Result<Void> add(@RequestBody User user) {
        userService.addUser(user, AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 修改账号角色（权限管理页）：操作人取自登录态，后端校验必须是校级
     * 示例请求体：{ "role": "dept" }
     */
    @PutMapping("/{userId}/role")
    public Result<Void> updateRole(@PathVariable String userId, @RequestBody Map<String, Object> body) {
        userService.updateRole(AuthContext.getUserId(), userId, str(body, "role"));
        return Result.ok(null);
    }

    /**
     * 启用 / 停用账号（权限管理页）：同样校验操作人必须是校级
     * 示例请求体：{ "status": 0 }
     */
    @PutMapping("/{userId}/status")
    public Result<Void> updateStatus(@PathVariable String userId, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") instanceof Number n ? n.intValue() : null;
        userService.updateStatus(AuthContext.getUserId(), userId, status);
        return Result.ok(null);
    }

    /** 从请求体里取字符串字段（字段就两三个，专门建 DTO 反而累赘） */
    private String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : String.valueOf(v);
    }
}
