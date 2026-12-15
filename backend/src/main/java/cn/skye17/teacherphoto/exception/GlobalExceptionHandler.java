// @author skye17
// 全局异常处理：业务层抛出的异常在这里统一"翻译"成前端能用的 JSON 响应，
// 避免 Controller 里到处写 try-catch，也避免把堆栈信息直接暴露给前端。
// 所有异常响应都是 Result 格式（含 success=false），前端 http.js 可以统一走 catch 分支。
package cn.skye17.teacherphoto.exception;

import cn.skye17.teacherphoto.common.BusinessException;
import cn.skye17.teacherphoto.common.ForbiddenException;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.config.OperationLogFilter;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@Slf4j // Lombok 提供的日志对象 log
@RestControllerAdvice // 拦截所有 @RestController 抛出的异常
public class GlobalExceptionHandler {

    // ── 自定义业务异常（带 code）──

    /** Service 层抛出 BusinessException → 按自带 code 返回 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e, HttpServletRequest request) {
        request.setAttribute(OperationLogFilter.ERROR_ATTR, e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    // ── 参数校验相关 ──

    /**
     * 请求体格式不被接口接受（典型场景：文件上传接口收到 JSON / 空请求体）。
     * 属于调用方写法问题，归为 400，避免被兜底成 500 让前端误判为服务端故障。
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleMediaType(HttpMediaTypeNotSupportedException e,
                                        HttpServletRequest request) {
        String message = "请求格式不正确：文件上传请使用 multipart/form-data";
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(400, message);
    }

    /** 缺少必填请求参数 → 400，明确提示缺哪个参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e,
                                           HttpServletRequest request) {
        String message = "缺少必要参数：" + e.getParameterName();
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(400, message);
    }

    /**
     * @Valid / @Validated 校验失败（spring-boot-starter-validation 提供）。
     * 把每个字段的校验错误拼成一条可读消息返回，前端可以直接展示。
     * 示例："工号不能为空; 姓名长度不能超过 20"
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValid(MethodArgumentNotValidException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "参数校验失败";
        }
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(400, message);
    }

    /** 权限不足（已登录但越权）→ 403，与参数错误（400）区分开 */
    @ExceptionHandler(ForbiddenException.class)
    public Result<Void> handleForbidden(ForbiddenException e, HttpServletRequest request) {
        String message = e.getMessage() == null ? "无权执行该操作" : e.getMessage();
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(403, message);
    }

    /**
     * 业务前置条件不满足（参数为空、工号重复、教师不存在等）→ 400。
     * 权限类异常请改抛 ForbiddenException（403），不要再用文案约定状态码。
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e,
                                              HttpServletRequest request) {
        String message = e.getMessage() == null ? "操作失败" : e.getMessage();
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(400, message);
    }

    // ── 兜底 ──

    /**
     * 兜底：未预期的异常 → 记录完整堆栈便于排查，对外只给笼统提示（不泄露内部细节）。
     * 同时打 error 日志，便于运维在后端看到完整堆栈。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e, HttpServletRequest request) {
        log.error("系统异常 [{} {}]", request.getMethod(), request.getRequestURI(), e);
        request.setAttribute(OperationLogFilter.ERROR_ATTR, "系统繁忙，请稍后重试");
        return Result.fail(500, "系统繁忙，请稍后重试");
    }
}
