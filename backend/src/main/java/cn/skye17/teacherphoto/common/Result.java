// @author skye17
// 统一响应结果类：所有接口都返回 { success, code, message, data, timestamp } 结构
// 前端 http.js 拦截器判断 success/code，减少对 HTTP 状态码的直接依赖，前后端约定更清晰
// success 是前端约定字段（http.js 读它），code 额外提供更细粒度的语义（400/403/500 等）
package cn.skye17.teacherphoto.common;

import lombok.Data;

@Data
public class Result<T> {
    /** 前端 http.js 拦截器依赖此字段判断请求是否成功 */
    private boolean success;
    /** 200 成功；400 参数/业务错误；401 未登录；403 无权；500 服务器内部错误 */
    private int code;
    /** 提示信息（成功/失败原因） */
    private String message;
    /** 业务数据（泛型：可以是列表、分页对象、任意实体） */
    private T data;
    /** 响应时间戳（毫秒），便于前端排查时序问题 */
    private long timestamp;

    // ── 成功工厂 ──────────────────────────────────────────────────

    /** 成功：带数据，code=200 */
    public static <T> Result<T> success(T data) {
        Result<T> r = new Result<>();
        r.success = true;
        r.code = 200;
        r.message = "success";
        r.data = data;
        r.timestamp = System.currentTimeMillis();
        return r;
    }

    /** 成功：无数据（写操作常用），code=200 */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 兼容旧代码的 ok 别名（之前 Controller 都在用 Result.ok(...)）。
     * 内部委托给 success，保持行为完全一致。
     */
    public static <T> Result<T> ok(T data) {
        return success(data);
    }

    // ── 失败工厂 ──────────────────────────────────────────────────

    /** 失败：自定义状态码 + 提示语 */
    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.success = false;
        r.code = code;
        r.message = message;
        r.timestamp = System.currentTimeMillis();
        return r;
    }

    /** 失败：默认 400，仅给提示语（业务异常最常用） */
    public static <T> Result<T> fail(String message) {
        return fail(400, message);
    }
}
