-- ============================================================
-- 增量迁移脚本（已有库升级用，2026-12）
-- @author skye17
-- 适用场景：数据库已经按旧版 schema.sql 建好，不希望 DROP 重建
-- 执行方式：mysql -u root -p teacher_photo < migration_2026-12.sql
-- 说明：脚本可重复执行——已存在的列/表会自动跳过
-- ============================================================
USE teacher_photo;

-- 1. 通用"列不存在才新增"的存储过程（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS）
DROP PROCEDURE IF EXISTS add_col_if_missing;
DELIMITER //
CREATE PROCEDURE add_col_if_missing(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl VARCHAR(512))
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND COLUMN_NAME = col
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE ', tbl, ' ADD COLUMN ', ddl);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- 2. t_score：新增手工评分标记（1 = 管理端手工录入，规则覆盖时跳过）
CALL add_col_if_missing('t_score', 'manual',
    'manual TINYINT NOT NULL DEFAULT 0 COMMENT ''是否手工评分：0规则/1手工'' AFTER period');

-- 3. 成果 / 继续教育：新增审核意见（驳回原因）
CALL add_col_if_missing('t_achievement', 'audit_remark',
    'audit_remark VARCHAR(200) DEFAULT NULL COMMENT ''审核意见（驳回原因）'' AFTER status');
CALL add_col_if_missing('t_edu_record', 'audit_remark',
    'audit_remark VARCHAR(200) DEFAULT NULL COMMENT ''审核意见（驳回原因）'' AFTER status');

DROP PROCEDURE IF EXISTS add_col_if_missing;

-- 4. 补齐旧版 schema.sql 缺失的业务表（已存在则跳过）
CREATE TABLE IF NOT EXISTS t_achievement (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    emp_no       VARCHAR(32)  NOT NULL COMMENT '教师工号 t_teacher.emp_no',
    category     VARCHAR(32)  NOT NULL COMMENT '大类：教学成果/科研成果/教研成果',
    type         VARCHAR(32)  NOT NULL COMMENT '分类：课题/论文/专利/竞赛/精品课/其他',
    sub_type     VARCHAR(32)  DEFAULT NULL COMMENT '细分：课题级别或竞赛类型，其余分类为空',
    title        VARCHAR(255) NOT NULL COMMENT '成果名称',
    content      TEXT COMMENT '成果内容（选填）',
    achieve_date VARCHAR(16)  DEFAULT NULL COMMENT '获得时间（yyyy-MM）',
    status       VARCHAR(16)  NOT NULL DEFAULT '待审核' COMMENT '待审核/已审核/已驳回',
    audit_remark VARCHAR(200) DEFAULT NULL COMMENT '审核意见（驳回原因）',
    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '填报时间',
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_achievement_emp (emp_no),
    INDEX idx_achievement_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教科研成果表';

CREATE TABLE IF NOT EXISTS t_achievement_file (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '附件主键',
    achievement_id BIGINT       NOT NULL COMMENT '所属成果 t_achievement.id',
    file_name      VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_path      VARCHAR(64)  NOT NULL COMMENT '存储文件名（UUID.pdf）',
    file_size      BIGINT       DEFAULT 0 COMMENT '文件大小（字节）',
    create_time    DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    INDEX idx_af_achievement (achievement_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教科研成果附件表';

CREATE TABLE IF NOT EXISTS t_edu_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    emp_no        VARCHAR(20)  NOT NULL COMMENT '教师工号',
    content       VARCHAR(200) NOT NULL COMMENT '学习内容',
    platform      VARCHAR(100) NOT NULL COMMENT '平台/单位/机构',
    hours         DECIMAL(5,1) NOT NULL COMMENT '学时',
    hour_type     VARCHAR(10)  NOT NULL COMMENT '学时性质：公共/专业',
    mode          VARCHAR(10)  NOT NULL COMMENT '学习方式：线上/线下',
    status        VARCHAR(10)  NOT NULL DEFAULT '待审核' COMMENT '审核状态：待审核/已审核/已驳回',
    audit_remark  VARCHAR(200) DEFAULT NULL COMMENT '审核意见（驳回原因）',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_emp_no (emp_no),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '继续教育上报记录';

CREATE TABLE IF NOT EXISTS t_edu_record_file (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    record_id   BIGINT       NOT NULL COMMENT '所属继续教育记录',
    file_name   VARCHAR(200) NOT NULL COMMENT '原始文件名',
    file_path   VARCHAR(200) NOT NULL COMMENT '磁盘存储文件名',
    file_size   BIGINT       NOT NULL COMMENT '文件大小（字节）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_record_id (record_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '继续教育记录 PDF 附件';

CREATE TABLE IF NOT EXISTS t_monthly_hours (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    emp_no      VARCHAR(20)  NOT NULL COMMENT '教师工号',
    year        INT          NOT NULL COMMENT '年份',
    month       INT          NOT NULL COMMENT '月份 1~12',
    hours       DECIMAL(6,1) NOT NULL DEFAULT 0 COMMENT '当月课时',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_emp_year_month (emp_no, year, month)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教师每月课时';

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

-- 5. 旧版样例数据工号修正（teacher01~05 -> T001~T005，与 t_user.emp_no 对齐）
UPDATE t_teacher SET emp_no = 'T001' WHERE emp_no = 'teacher01';
UPDATE t_teacher SET emp_no = 'T002' WHERE emp_no = 'teacher02';
UPDATE t_teacher SET emp_no = 'T003' WHERE emp_no = 'teacher03';
UPDATE t_teacher SET emp_no = 'T004' WHERE emp_no = 'teacher04';
UPDATE t_teacher SET emp_no = 'T005' WHERE emp_no = 'teacher05';
