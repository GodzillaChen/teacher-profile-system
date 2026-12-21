// @author skye17
// 认证接口：登录（签发 token）+ 退出登录（注销 token）
// 独立于 /api/users 的原因：登录是"认证"行为，和账号管理（增删改查）是两类关注点
//
// 已实现接口：
//   POST /api/auth/login   请求体 { "userId": "admin", "password": "123456" }
//                          成功返回 { "token": "...", "user": {脱敏账号} }
//   POST /api/auth/logout  注销当前 token（兼容 Authorization 头与 token 参数）
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.config.AuthInterceptor;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.service.TokenService;
import cn.skye17.teacherphoto.service.UserService;
import cn.skye17.teacherphoto.support.permission.RolePermissionMatrix;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final TokenService tokenService;

    /**
     * 登录：校验通过后签发 Redis token，返回 { token, user }
     * user 已脱敏（密码置空），前端据此加载对应角色菜单
     * 失败由 GlobalExceptionHandler 统一转成 Result.fail(400, "密码错误" 等)
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        User user = userService.login(body.get("userId"), body.get("password"));
        // 权限清单跟角色一起下发：前端菜单与按钮只看这一份，不在前端复制权限矩阵
        user.setPermissions(RolePermissionMatrix.permissionsOf(user.getRole()));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", tokenService.createToken(user));
        data.put("user", user);
        return Result.ok(data);
    }

    /** 退出登录：删除 Redis 中的 token，旧 token 立即失效 */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        tokenService.removeToken(AuthInterceptor.extractToken(request));
        return Result.ok(null);
    }

    /**
     * 修改密码：校验原密码后更新当前账号
     * 请求体：{ "oldPassword": "123456", "newPassword": "abc123" }
     */
    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        userService.changePassword(AuthContext.getUserId(),
                body.get("oldPassword"), body.get("newPassword"));
        return Result.ok(null);
    }
}
