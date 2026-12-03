// @author skye17
// 全局操作日志过滤器：所有 /api/** 请求结束后自动落一条日志
// 记录内容：操作人、角色、部门、操作名称、请求方法/路径、参数、结果、失败原因、IP、耗时
// 安全处理：登录密码、token 参数统一脱敏；日志写入失败不影响正常业务
package cn.skye17.teacherphoto.config;

import cn.skye17.teacherphoto.entity.OperationLog;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.OperationLogService;
import cn.skye17.teacherphoto.service.TokenService;
import cn.skye17.teacherphoto.support.OperationActionResolver;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
@Slf4j
public class OperationLogFilter extends OncePerRequestFilter {

    /** AuthInterceptor 校验通过后把当前账号放进 request，供本过滤器读取 */
    public static final String USER_ATTR = "op_log_user";

    /** 业务异常/鉴权失败时写入的失败原因 */
    public static final String ERROR_ATTR = "op_log_error";

    private final OperationLogService operationLogService;
    private final TokenService tokenService;
    private final UserMapper userMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/api/")
                || HttpMethod.OPTIONS.matches(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long start = System.currentTimeMillis();
        String uri = request.getRequestURI();
        String method = request.getMethod();
        boolean json = request.getContentType() != null
                && request.getContentType().toLowerCase().contains("application/json");

        // JSON 请求包一层缓存，请求结束后才能读到请求体（用于记录参数）
        HttpServletRequest req = json ? new ContentCachingRequestWrapper(request) : request;

        // 退出登录会把 token 删除，必须在请求前解析出操作人
        User preUser = null;
        if ("/api/auth/logout".equals(uri)) {
            String uid = tokenService.resolveUserId(AuthInterceptor.extractToken(request));
            if (uid != null) {
                preUser = findUser(uid);
            }
        }

        Throwable thrown = null;
        try {
            chain.doFilter(req, response);
        } catch (Throwable t) {
            thrown = t;
            throw t;
        } finally {
            try {
                writeLog(req, response, uri, method, preUser, start, thrown);
            } catch (Exception e) {
                log.warn("操作日志记录异常：{}", e.getMessage());
            }
        }
    }

    private void writeLog(HttpServletRequest request, HttpServletResponse response, String uri,
                          String method, User preUser, long start, Throwable thrown) {
        String body = "";
        if (request instanceof ContentCachingRequestWrapper wrapper) {
            body = new String(wrapper.getContentAsByteArray(), StandardCharsets.UTF_8);
        }

        User user = (User) request.getAttribute(USER_ATTR);
        if (user == null) {
            user = preUser;
        }
        String loginUid = null;
        if ("/api/auth/login".equals(uri) && !body.isBlank()) {
            loginUid = jsonValue(body, "userId");
            if (user == null && loginUid != null) {
                user = findUser(loginUid);
            }
        }

        String params;
        if ("/api/auth/login".equals(uri)) {
            // 登录请求只记录工号，密码无论请求体是否合法都绝不落库
            params = loginUid == null ? "" : "userId=" + loginUid;
        } else {
            params = body.isBlank() ? queryParams(request) : body;
            if (params.isBlank() && request.getContentType() != null
                    && request.getContentType().contains("multipart/form-data")) {
                params = "文件上传";
            }
            params = mask(params);
        }

        String error = (String) request.getAttribute(ERROR_ATTR);
        if (error == null && thrown != null) {
            error = thrown.getMessage();
        }
        if (error == null && response.getStatus() >= 400) {
            error = "HTTP " + response.getStatus();
        }

        // 管理员正常查看日志不产生新日志，避免刷屏；非管理员越权访问仍要记录
        if (uri.startsWith("/api/operation-logs") && error == null) {
            return;
        }

        OperationLog entry = new OperationLog();
        entry.setUserId(user != null ? user.getUserId() : loginUid);
        entry.setUserName(user != null ? user.getName() : null);
        entry.setRole(user != null ? user.getRole() : null);
        entry.setDept(user != null ? user.getDept() : null);
        entry.setMethod(method);
        entry.setUri(truncate(uri, 255));
        entry.setAction(OperationActionResolver.resolve(method, uri));
        entry.setParams(params);
        entry.setResult(error == null ? "成功" : "失败");
        entry.setMessage(error == null ? null : truncate(error, 500));
        entry.setIp(truncate(clientIp(request), 64));
        entry.setDurationMs(System.currentTimeMillis() - start);
        operationLogService.record(entry);
    }

    private User findUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        return userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUserId, userId));
    }

    private String queryParams(HttpServletRequest request) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String[]> e : request.getParameterMap().entrySet()) {
            String value = String.join(",", e.getValue());
            if ("token".equalsIgnoreCase(e.getKey())) {
                value = "***";
            }
            if (sb.length() > 0) {
                sb.append("&");
            }
            sb.append(e.getKey()).append("=").append(value);
        }
        return sb.toString();
    }

    private String jsonValue(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    /** 密码、token 脱敏；参数最长保留 1000 字符 */
    private String mask(String text) {
        if (text == null) {
            return null;
        }
        String s = text.replaceAll("(?i)(\"password\"\\s*:\\s*\")[^\"]*(\")", "$1***$2");
        s = s.replaceAll("(?i)(\"token\"\\s*:\\s*\")[^\"]*(\")", "$1***$2");
        // 兼容非标准 JSON / 表单参数：password:xxx、password=xxx、token=xxx
        s = s.replaceAll("(?i)(password\\s*[:=]\\s*\"?)[^\\s&,\"}]+", "$1***");
        s = s.replaceAll("(?i)(token\\s*[:=]\\s*\"?)[^\\s&,\"}]+", "$1***");
        return truncate(s, 1000);
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp;
        }
        return request.getRemoteAddr();
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
