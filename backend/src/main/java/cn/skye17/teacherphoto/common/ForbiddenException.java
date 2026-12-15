// @author skye17
// 权限异常：明确表示"已登录但无权访问/操作"，由 GlobalExceptionHandler 统一翻译为 403。
// 与 IllegalArgumentException（参数/业务前置条件错误，400）区分开，
// 前端与操作日志可以准确识别"越权"而不是"参数写错了"。
package cn.skye17.teacherphoto.common;

public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
