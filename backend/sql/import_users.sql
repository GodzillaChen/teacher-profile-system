-- ============================================================
-- 系统账号 + 评价维度数据导入脚本（可重复执行，替换 mock.js 的最后一块拼图）
-- @author skye17
-- 说明：
--   t_user.teacher01~05 关联真实教师 T001~T005（姓名/部门与 t_teacher 保持一致），
--   管理类账号（admin/dept01）不关联教师档案，emp_no 为 NULL
--   密码为教学演示明文，生产环境必须加密存储（如 BCrypt）
-- ============================================================
USE teacher_photo;

-- ---------- 1. 系统账号表 ----------
DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    user_id     VARCHAR(20) NOT NULL                COMMENT '登录工号（业务主键，唯一）',
    password    VARCHAR(64) NOT NULL                COMMENT '登录密码（教学演示为明文）',
    name        VARCHAR(50) NOT NULL                COMMENT '姓名',
    dept        VARCHAR(50) DEFAULT NULL            COMMENT '所属部门',
    role        VARCHAR(10) NOT NULL DEFAULT 'teacher' COMMENT '角色 teacher/dept/admin',
    emp_no      VARCHAR(20) DEFAULT NULL            COMMENT '关联教师工号 t_teacher.emp_no（管理账号为 NULL）',
    status      TINYINT     NOT NULL DEFAULT 1      COMMENT '账号状态 1正常 0停用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统账号表';

INSERT INTO t_user (user_id, password, name, dept, role, emp_no, status) VALUES
('satc_cj7x3', 'Cjj6#Sc9!Hx', '陈佳驹', '数字信息与服务', 'admin', 'T002', 1),
('satc_lq9k4', 'Lqc#Sc7!Kp', '赖秦超', '人事处', 'admin', NULL, 1),
('hr01',      '123456', '人事管理员', '人事处', 'hr', NULL, 1),
('dept01',    '123456', '王主任', '智能控制与应用', 'dept',    NULL,   1),
('teacher01', '123456', '蔡越',   '智能控制与应用', 'teacher', 'T001', 1),
('teacher02', '123456', '陈佳驹', '数字信息与服务', 'teacher', 'T002', 1),
('teacher03', '123456', '晏雨欣', '智能控制与应用', 'teacher', 'T003', 1),
('teacher04', '123456', '黄龙',   '先进装备制造',   'teacher', 'T004', 1),
('teacher05', '123456', '邹江',   '数字信息与服务', 'teacher', 'T005', 1);

-- ---------- 2. 能力评价维度表（全站图表/报告共用的五个维度） ----------
DROP TABLE IF EXISTS t_dimension;
CREATE TABLE t_dimension (
    id   INT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    name VARCHAR(20) NOT NULL                COMMENT '维度名称',
    sort INT         NOT NULL DEFAULT 0      COMMENT '排序号（越小越靠前）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='能力评价维度表';

INSERT INTO t_dimension (name, sort) VALUES
('教学实绩', 1),
('科研产出', 2),
('教研发展', 3),
('专业成长', 4),
('师德师风', 5);
