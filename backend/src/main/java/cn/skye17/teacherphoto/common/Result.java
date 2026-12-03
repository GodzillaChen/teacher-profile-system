// @author skye17
// 统一响应结果类：所有接口都返回 { code, message, data } 结构
// 前端只需判断 code 是否为 200，减少对 HTTP 状态码的直接依赖，前后端约定更清晰
package cn.skye17.teacherphoto.common;

import lombok.Data;

@Data
public class Result<T> {
    private int code;       // 200 成功，500 失败，409 数据重复
    private String message; // 提示信息（成功/失败原因）
    private T data;         // 业务数据（泛型：可以是列表、分页对象、任意实体）

    // 成功：带数据
    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.setCode(200);
        r.setMessage("success");
        r.setData(data);
        return r;
    }

    // 失败：自定义状态码 + 提示语
    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMessage(message);
        return r;
    }
}
