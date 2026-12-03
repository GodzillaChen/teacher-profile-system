// @author skye17
// 操作日志实体：与 t_operation_log 表字段一一对应
// 由 OperationLogFilter 在每个 /api/** 请求结束后写入，管理端可按条件查询
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_operation_log")
public class OperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录工号 */
    private String userId;

    /** 操作人姓名 */
    private String userName;

    /** 角色：teacher / dept / admin */
    private String role;

    /** 所属部门 */
    private String dept;

    /** HTTP 方法 */
    private String method;

    /** 请求路径 */
    private String uri;

    /** 操作名称（中文，如“新增教师”“审核教科研成果”） */
    private String action;

    /** 请求参数（密码、token 已脱敏，最多 1000 字符） */
    private String params;

    /** 结果：成功 / 失败 */
    private String result;

    /** 失败原因 */
    private String message;

    /** 客户端 IP */
    private String ip;

    /** 耗时（毫秒） */
    private Long durationMs;

    /** 操作时间（数据库默认值） */
    private LocalDateTime createTime;
}
