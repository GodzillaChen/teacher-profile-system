-- ============================================================
-- 增量迁移脚本：引入人事（hr）角色 + 单级审核留痕（2026-12）
-- @author skye17
-- 适用场景：数据库已按旧版 schema.sql 建好，不希望 DROP 重建
-- 执行方式：mysql -u root -p teacher_photo < migration_hr_audit.sql
-- 说明：
--   1) 脚本可重复执行——已存在的列/索引/表会自动跳过
--   2) 不新增任何审核状态值，也不重置存量业务数据（已审核记录保持效力）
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

-- 2. 通用"索引不存在才新增"的存储过程
DROP PROCEDURE IF EXISTS add_idx_if_missing;
DELIMITER //
CREATE PROCEDURE add_idx_if_missing(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND INDEX_NAME = idx
    ) THEN
        SET @ddl = CONCAT('CREATE INDEX ', idx, ' ON ', tbl, ' (', cols, ')');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- 3. 业务表补"最近一次审核人"三列（历史数据为 NULL，前端显示「历史审核」）
CALL add_col_if_missing('t_achievement', 'audit_by',
    'audit_by VARCHAR(20) DEFAULT NULL COMMENT ''最近一次审核人登录工号'' AFTER audit_remark');
CALL add_col_if_missing('t_achievement', 'audit_by_role',
    'audit_by_role VARCHAR(10) DEFAULT NULL COMMENT ''最近一次审核人角色 hr/admin（历史数据可为空）'' AFTER audit_by');
CALL add_col_if_missing('t_achievement', 'audit_time',
    'audit_time DATETIME DEFAULT NULL COMMENT ''最近一次审核时间'' AFTER audit_by_role');

CALL add_col_if_missing('t_edu_record', 'audit_by',
    'audit_by VARCHAR(20) DEFAULT NULL COMMENT ''最近一次审核人登录工号'' AFTER audit_remark');
CALL add_col_if_missing('t_edu_record', 'audit_by_role',
    'audit_by_role VARCHAR(10) DEFAULT NULL COMMENT ''最近一次审核人角色 hr/admin（历史数据可为空）'' AFTER audit_by');
CALL add_col_if_missing('t_edu_record', 'audit_time',
    'audit_time DATETIME DEFAULT NULL COMMENT ''最近一次审核时间'' AFTER audit_by_role');

-- 4. 审核队列索引：按状态筛选 + 按审核时间排序
CALL add_idx_if_missing('t_achievement', 'idx_achievement_status_audit', 'status, audit_time');
CALL add_idx_if_missing('t_edu_record', 'idx_edu_status_audit', 'status, audit_time');

DROP PROCEDURE IF EXISTS add_col_if_missing;
DROP PROCEDURE IF EXISTS add_idx_if_missing;

-- 5. 审核流水表：业务表只记最近一次审核人，完整历史（驳回→重提→再驳回）在此追溯
CREATE TABLE IF NOT EXISTS t_audit_record (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    biz_type     VARCHAR(16)  NOT NULL COMMENT '业务类型 achievement/edu_record',
    biz_id       BIGINT       NOT NULL COMMENT '业务主键',
    emp_no       VARCHAR(20)  NOT NULL COMMENT '数据所属教师工号（按人追溯用）',
    action       VARCHAR(16)  NOT NULL COMMENT '动作 APPROVE/REJECT',
    from_status  VARCHAR(16)  NOT NULL COMMENT '动作前状态',
    to_status    VARCHAR(16)  NOT NULL COMMENT '动作后状态',
    auditor_id   VARCHAR(20)  NOT NULL COMMENT '审核人工号',
    auditor_name VARCHAR(50)  DEFAULT NULL COMMENT '审核人姓名（快照）',
    auditor_role VARCHAR(10)  NOT NULL COMMENT '审核人角色 hr/admin（快照）',
    auditor_dept VARCHAR(50)  DEFAULT NULL COMMENT '审核人当时部门（快照）',
    remark       VARCHAR(200) DEFAULT NULL COMMENT '审核意见 / 驳回原因',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    PRIMARY KEY (id),
    KEY idx_biz (biz_type, biz_id),
    KEY idx_emp (emp_no, create_time),
    KEY idx_auditor (auditor_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核流水（单级审核全量留痕）';

-- 6. 存量"已审核"仅回填审核时间（审核人无法考证，保持 NULL）
--    不重置任何业务状态：状态回退会连带影响评分、画像与看板
UPDATE t_achievement SET audit_time = update_time
 WHERE status = '已审核' AND audit_time IS NULL;
UPDATE t_edu_record SET audit_time = update_time
 WHERE status = '已审核' AND audit_time IS NULL;

-- 7. 角色取值注释补 hr（列宽 VARCHAR(10) 足够，无类型变更）
ALTER TABLE t_user
    MODIFY COLUMN role VARCHAR(10) NOT NULL DEFAULT 'teacher'
    COMMENT '角色 teacher/dept/hr/admin';
