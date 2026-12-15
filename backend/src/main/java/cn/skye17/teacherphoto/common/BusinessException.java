// @author skye17
// 业务异常：Service 层抛出此异常，由 GlobalExceptionHandler 统一翻译成 Result.fail(code, message)。
// 与 IllegalArgumentException 的区别：
//   - IllegalArgumentException：参数校验/业务前置条件不满足，code 固定 400
//   - BusinessException：需要自定义 code（如 401/403/409），语义更明确
// 推荐：业务层统一抛 IllegalArgumentException（400），只有需要特殊状态码时才用 BusinessException
package cn.skye17.teacherphoto.common;

public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
