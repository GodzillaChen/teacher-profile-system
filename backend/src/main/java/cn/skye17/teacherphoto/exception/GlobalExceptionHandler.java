// @author skye17
// 全局异常处理：业务层抛出的异常在这里统一"翻译"成前端能用的 JSON 响应，
// 避免Controller 里到处写 try-catch，也避免把堆栈信息直接暴露给前端
package cn.skye17.teacherphoto.exception;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.config.OperationLogFilter;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j // Lombok 提供的日志对象 log
@RestControllerAdvice // 拦截所有 @RestController 抛出的异常
public class GlobalExceptionHandler {

    /** 缺少必填请求参数 → 400，明确提示缺哪个参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e,
                                           HttpServletRequest request) {
        String message = "缺少必要参数：" + e.getParameterName();
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(400, message);
    }

    /** 业务异常（参数缺失、工号重复等可预期的错误）→ 返回 400，语义为"客户端参数/数据问题" */
    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e,
                                              HttpServletRequest request) {
        String message = e.getMessage() == null ? "操作失败" : e.getMessage();
        request.setAttribute(OperationLogFilter.ERROR_ATTR, message);
        return Result.fail(400, message);
    }

    /** 兜底：未预期的异常 → 记录完整堆栈便于排查，对外只给笼统提示（不泄露内部细节） */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e, HttpServletRequest request) {
        log.error("系统异常", e);
        request.setAttribute(OperationLogFilter.ERROR_ATTR, "系统繁忙，请稍后重试");
        return Result.fail(500, "系统繁忙，请稍后重试");
    }
}
