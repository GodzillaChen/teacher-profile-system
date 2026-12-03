// @author skye17
// 统一登录拦截器：所有 /api/** 请求先校验 token，再放行到 Controller。
// token 来源优先级：
//   1. 请求头 Authorization: Bearer <token>（前端 axios 自动携带）
//   2. 请求参数 token（浏览器直接打开的 PDF 下载链接无法自定义请求头，走这个兜底）
// 校验通过后把当前账号放入 AuthContext；失败返回 code=401 的 JSON（HTTP 状态仍为 200，
// 与项目"前端只看 body.code"的统一约定保持一致）。
package cn.skye17.teacherphoto.config;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.TokenService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenService tokenService;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        // CORS 预检请求不带业务身份，直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String userId = tokenService.resolveUserId(extractToken(request));
        if (userId == null) {
            request.setAttribute(OperationLogFilter.ERROR_ATTR, "登录已失效，请重新登录");
            writeUnauthorized(response);
            return false;
        }
        // 每次请求按 token 查一次账号：角色变更、停用可立即生效（账号表很小，开销可忽略）
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, userId));
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            request.setAttribute(OperationLogFilter.ERROR_ATTR, "登录已失效，请重新登录");
            writeUnauthorized(response);
            return false;
        }
        user.setPassword(null); // 放进上下文的账号同样脱敏，避免被日志/调试带出密码
        // 留给操作日志过滤器读取：AuthContext 会在请求结束时清理，request 属性不会
        request.setAttribute(OperationLogFilter.USER_ATTR, user);
        AuthContext.set(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 请求结束必须清理线程变量，防止 Tomcat 线程复用时把上一个用户身份带给下一个请求
        AuthContext.clear();
    }

    /** 从请求头 Authorization: Bearer 或请求参数 token 中取 token */
    public static String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        String param = request.getParameter("token");
        return param == null || param.isBlank() ? null : param.trim();
    }

    /** 返回统一的 401 响应体 */
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"message\":\"登录已失效，请重新登录\",\"data\":null}");
    }
}
