-- @author skye17
-- 操作日志表：记录系统所有接口操作（谁、何时、做了什么、结果如何）
-- 软著/运维用途：可追溯教师填报、管理者审核、账号与部门变更等全部操作
CREATE TABLE IF NOT EXISTS t_operation_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     VARCHAR(64)  DEFAULT NULL COMMENT '登录工号',
    user_name   VARCHAR(64)  DEFAULT NULL COMMENT '操作人姓名',
    role        VARCHAR(20)  DEFAULT NULL COMMENT '角色：teacher/dept/admin',
    dept        VARCHAR(64)  DEFAULT NULL COMMENT '所属部门',
    method      VARCHAR(10)  NOT NULL COMMENT 'HTTP 方法',
    uri         VARCHAR(255) NOT NULL COMMENT '请求路径',
    action      VARCHAR(100) NOT NULL COMMENT '操作名称（中文）',
    params      VARCHAR(1000) DEFAULT NULL COMMENT '请求参数（密码、令牌已脱敏）',
    result      VARCHAR(20)  NOT NULL COMMENT '结果：成功/失败',
    message     VARCHAR(500) DEFAULT NULL COMMENT '失败原因',
    ip          VARCHAR(64)  DEFAULT NULL COMMENT '客户端 IP',
    duration_ms BIGINT       DEFAULT 0 COMMENT '耗时（毫秒）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_op_user (user_id),
    KEY idx_op_time (create_time),
    KEY idx_op_action (action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统操作日志';
