-- ============================================================
-- 部门字典表（可重复执行）
-- @author skye17
-- 说明：部门名称由管理端「部门管理」页面动态维护；
--       改名时后端会同步更新 t_teacher.dept 与 t_user.dept 中的引用，
--       删除时若仍有教师/账号引用会被拒绝，保证数据一致性
-- ============================================================
USE teacher_photo;

DROP TABLE IF EXISTS t_dept;
CREATE TABLE t_dept (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    name        VARCHAR(50) NOT NULL                COMMENT '部门名称（全校唯一）',
    sort        INT         NOT NULL DEFAULT 0      COMMENT '排序号（越小越靠前，页面下拉按此排序）',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 唯一索引：部门名不允许重复，改名/新增时靠它兜底
    UNIQUE KEY uk_name (name),
    KEY idx_sort (sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门字典表';

-- 种子数据：四个部门（与教师/账号数据保持一致）
INSERT INTO t_dept (name, sort) VALUES
('智能控制与应用', 1),
('先进装备制造',   2),
('数字信息与服务', 3),
('公共基础',       4);
