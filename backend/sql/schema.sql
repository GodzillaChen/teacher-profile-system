-- ============================================================
-- 青年教师数字画像评价系统 - MySQL 建库建表脚本
-- @author skye17
-- 使用方法：用 Navicat / MySQL 命令行执行本文件即可
-- ============================================================

-- 1. 创建数据库（utf8mb4 支持完整中文和 emoji）
CREATE DATABASE IF NOT EXISTS teacher_photo DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE teacher_photo;

-- 2. 教师信息表（字段与前端"教师信息"弹窗一一对应）
DROP TABLE IF EXISTS t_teacher;
CREATE TABLE t_teacher (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    emp_no          VARCHAR(20)  NOT NULL                COMMENT '工号（业务主键，唯一）',
    name            VARCHAR(50)  NOT NULL                COMMENT '姓名',
    gender          VARCHAR(4)   DEFAULT '男'            COMMENT '性别 男/女',
    age             INT          DEFAULT NULL            COMMENT '年龄',
    ethnicity       VARCHAR(20)  DEFAULT '汉族'          COMMENT '民族',
    political       VARCHAR(20)  DEFAULT '群众'          COMMENT '政治面貌',
    phone           VARCHAR(20)  DEFAULT NULL            COMMENT '联系电话',
    employ_date     DATE         DEFAULT NULL            COMMENT '入职时间',
    quit_date       DATE         DEFAULT NULL            COMMENT '离职时间（在职为 NULL）',
    teach_years     INT          DEFAULT 0               COMMENT '从教年限',
    title           VARCHAR(20)  DEFAULT NULL            COMMENT '教师序列职称 助教/讲师/副教授/教授',
    dept            VARCHAR(50)  DEFAULT NULL            COMMENT '所属部门',
    employ_status   VARCHAR(10)  DEFAULT '在职'          COMMENT '职工属性 在职/挂职/外聘/离职',
    post_category   VARCHAR(10)  DEFAULT NULL            COMMENT '岗位大类 专任教师/兼课教师',
    teacher_type    VARCHAR(10)  DEFAULT NULL            COMMENT '教师类型 公共教师/专业教师',
    ethics_issue    TINYINT      NOT NULL DEFAULT 0      COMMENT '师德师风问题 0无/1有（有则师德师风维度记0分）',
    ethics_remark   VARCHAR(200) DEFAULT NULL            COMMENT '师德师风问题说明',
    teach_cert      VARCHAR(50)  DEFAULT NULL            COMMENT '教师资格证类型',
    job_cert        VARCHAR(50)  DEFAULT NULL            COMMENT '职业资格证书',
    education       VARCHAR(20)  DEFAULT NULL            COMMENT '最高学历',
    degree          VARCHAR(20)  DEFAULT NULL            COMMENT '学位',
    study_type      VARCHAR(20)  DEFAULT NULL            COMMENT '学习性质 全日制/非全日制',
    graduate_school VARCHAR(100) DEFAULT NULL            COMMENT '毕业学校',
    major           VARCHAR(100) DEFAULT NULL            COMMENT '所学专业',
    status          TINYINT      NOT NULL DEFAULT 1      COMMENT '账号状态 1正常 0停用',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 唯一索引：1000 人并发下同时新增同一工号，靠数据库唯一约束兜底防重（比"先查再插"更可靠）
    UNIQUE KEY uk_emp_no (emp_no),
    -- 普通索引：查询接口按姓名/工号关键词、按部门筛选，走索引避免全表扫描
    -- 这是在 1000 并发下让查询保持毫秒级的关键
    KEY idx_name (name),
    KEY idx_dept (dept)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师信息表';

-- 3. 系统账号表（登录 + 账号管理；teacher 账号通过 emp_no 关联教师档案）
DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    user_id     VARCHAR(20) NOT NULL                COMMENT '登录工号（业务主键，唯一）',
    password    VARCHAR(64) NOT NULL                COMMENT '登录密码（教学演示为明文）',
    name        VARCHAR(50) NOT NULL                COMMENT '姓名',
    dept        VARCHAR(50) DEFAULT NULL            COMMENT '所属部门',
    role        VARCHAR(10) NOT NULL DEFAULT 'teacher' COMMENT '角色 teacher/dept/hr/admin',
    emp_no      VARCHAR(20) DEFAULT NULL            COMMENT '关联教师工号 t_teacher.emp_no（管理账号为 NULL）',
    status      TINYINT     NOT NULL DEFAULT 1      COMMENT '账号状态 1正常 0停用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统账号表';

-- 4. 能力评价维度表（全站图表/报告共用的五个维度，按 sort 排序输出）
DROP TABLE IF EXISTS t_dimension;
CREATE TABLE t_dimension (
    id   INT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    name VARCHAR(20) NOT NULL                COMMENT '维度名称',
    sort INT         NOT NULL DEFAULT 0      COMMENT '排序号（越小越靠前）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='能力评价维度表';

-- 8. 教师能力评分表（每人每学期每维度一条记录，画像页雷达图与 AI 点评的取数来源）
DROP TABLE IF EXISTS t_score;
CREATE TABLE t_score (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    emp_no      VARCHAR(20)  NOT NULL                COMMENT '教师工号，对应 t_teacher.emp_no',
    dim_name    VARCHAR(20)  NOT NULL                COMMENT '维度名称，对应 t_dimension.name',
    score       DECIMAL(5,1) NOT NULL                COMMENT '得分 0~100，保留一位小数',
    period      VARCHAR(20)  NOT NULL DEFAULT '2025-2026-2' COMMENT '评价周期（学年-学期）',
    manual      TINYINT      NOT NULL DEFAULT 0      COMMENT '是否手工评分：0规则计算/1管理端手工录入（规则覆盖时跳过）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 同一教师同一维度同一周期只能有一条评分：重复导入时靠唯一索引报错，避免脏数据
    UNIQUE KEY uk_emp_dim_period (emp_no, dim_name, period),
    -- 画像页按工号查询评分，走索引保持毫秒级
    KEY idx_emp_no (emp_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师能力评分表';

-- 12. 教师培训记录表（画像页「培训数据」「成长轨迹」「学时汇总」「学时分类汇总」的取数来源）
DROP TABLE IF EXISTS t_training;
CREATE TABLE t_training (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    emp_no      VARCHAR(20)  NOT NULL                COMMENT '教师工号，对应 t_teacher.emp_no',
    title       VARCHAR(100) NOT NULL                COMMENT '培训/课程/实践名称',
    category    VARCHAR(20)  NOT NULL                COMMENT '学时分类：师德师风/教学能力/企业实践/教研科研/其他',
    train_type  VARCHAR(10)  NOT NULL                COMMENT '参与形式：培训/课程/实践',
    train_date  DATE         NOT NULL                COMMENT '完成（或开始）日期',
    hours       DECIMAL(5,1) NOT NULL DEFAULT 0      COMMENT '获得学时',
    credit      DECIMAL(5,1) NOT NULL DEFAULT 0      COMMENT '获得学分（一般 = 学时/10）',
    status      VARCHAR(10)  NOT NULL DEFAULT '已完成' COMMENT '状态：已完成/进行中',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 复合索引：画像页固定按"某位教师 + 时间段"查询，emp_no 在前、train_date 在后最贴合查询模式
    KEY idx_emp_date (emp_no, train_date),
    -- 分类统计（学时分类汇总饼图）按 emp_no + category 扫描，同样是复合索引
    KEY idx_emp_category (emp_no, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师培训记录表';

-- 13. 年度学时目标表（每年每个学时分类的目标学时，用于「学时汇总」完成率与分类进度条）
DROP TABLE IF EXISTS t_hour_target;
CREATE TABLE t_hour_target (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    emp_no       VARCHAR(20)  NOT NULL                COMMENT '教师工号，对应 t_teacher.emp_no',
    year         INT          NOT NULL                COMMENT '年度，如 2026',
    category     VARCHAR(20)  NOT NULL                COMMENT '学时分类，与 t_training.category 取值一致',
    target_hours DECIMAL(5,1) NOT NULL DEFAULT 0      COMMENT '该分类年度目标学时',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 同一教师同一年度同一分类只能有一条目标：避免重复录入导致完成率翻倍
    UNIQUE KEY uk_emp_year_category (emp_no, year, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='年度学时目标表';

-- 14. 计划任务表（画像页「计划任务」清单）
DROP TABLE IF EXISTS t_plan_task;
CREATE TABLE t_plan_task (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    emp_no      VARCHAR(20) NOT NULL                COMMENT '教师工号，对应 t_teacher.emp_no',
    title       VARCHAR(100) NOT NULL               COMMENT '任务名称',
    deadline    DATE        NOT NULL                COMMENT '截止时间',
    status      VARCHAR(10) NOT NULL DEFAULT '未开始' COMMENT '状态：已完成/进行中/未开始',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- 按教师 + 截止时间排序输出，走复合索引免得排序时扫全表
    KEY idx_emp_deadline (emp_no, deadline)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='计划任务表';

-- 9. 账号种子数据（校级管理员仅陈佳驹/赖秦超两位；部门/教师演示账号密码均为 123456）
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

-- 10. 评价维度种子数据
INSERT INTO t_dimension (name, sort) VALUES
('教学实绩', 1), ('科研产出', 2), ('教研发展', 3), ('专业成长', 4), ('师德师风', 5);

-- 15. 部门字典表（管理端「部门管理」页面动态维护；改名同步 t_teacher/t_user，删除需先转移人员）
DROP TABLE IF EXISTS t_dept;
CREATE TABLE t_dept (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键，自增',
    name        VARCHAR(50) NOT NULL                COMMENT '部门名称（全校唯一）',
    sort        INT         NOT NULL DEFAULT 0      COMMENT '排序号（越小越靠前，页面下拉按此排序）',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name),
    KEY idx_sort (sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门字典表';

-- 15.1 部门种子数据（与教师/账号数据保持一致）
INSERT INTO t_dept (name, sort) VALUES
('智能控制与应用', 1),
('先进装备制造',   2),
('数字信息与服务', 3),
('公共基础',       4);

-- 11. 教师样例数据（供新环境快速联调，已有真实数据时请改用 import_teachers.sql 导入）
--     注意：工号必须与上面 t_user 的 emp_no 保持一致（T001~T005），否则教师账号登录后看不到档案
INSERT INTO t_teacher (emp_no, name, gender, age, political, phone, employ_date, teach_years, title, dept, education, degree, study_type, graduate_school, major) VALUES
('T001', '蔡越',   '男', 24, '群众',     '18982115338', '2025-08-25', 1,  NULL,    '智能控制与应用', '本科', '学士', '全日制',   '西华师范大学', '应用电子技术教育'),
('T002', '陈佳驹', '男', 24, '群众',     '14708122741', '2025-09-15', 1,  NULL,    '数字信息与服务', '本科', NULL,   '非全日制', '成都信息工程大学', '信息管理与信息系统'),
('T003', '晏雨欣', '女', 27, '中共党员', '18992015102', '2024-11-21', 3,  NULL,    '智能控制与应用', '本科', '学士', '全日制',   '兰州理工大学技术工程学院', '电气自动化及其自动化'),
('T004', '黄龙',   '男', 34, '中共党员', '17381138995', '2024-06-12', 6,  NULL,    '先进装备制造', '本科', '学士', '全日制', '华北水利水电大学', '电气工程及其自动化'),
('T005', '邹江',   '男', 30, '群众',     '15723141003', '2025-09-11', 5,  NULL,    '数字信息与服务', '本科', '学士', '全日制', '重庆第二师范学院', '物联网工程');

-- ============================================================
-- 以下为业务扩展表（成果 / 继续教育 / 每月课时 / 操作日志）
-- 与 backend/sql 下同名单独脚本内容一致；全量初始化只需执行本文件
-- ============================================================

-- 16. 教科研成果表（教师填报 + 审核）
DROP TABLE IF EXISTS t_achievement;
CREATE TABLE t_achievement (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    emp_no       VARCHAR(32)  NOT NULL COMMENT '教师工号 t_teacher.emp_no',
    category     VARCHAR(32)  NOT NULL COMMENT '大类：教学成果/科研成果/教研成果',
    type         VARCHAR(32)  NOT NULL COMMENT '分类：课题/论文/专利/竞赛/精品课/其他',
    sub_type     VARCHAR(32)  DEFAULT NULL COMMENT '细分：课题级别或竞赛类型，其余分类为空',
    title        VARCHAR(255) NOT NULL COMMENT '成果名称',
    content      TEXT COMMENT '成果内容（选填）',
    achieve_date VARCHAR(16)  DEFAULT NULL COMMENT '获得时间（yyyy-MM）',
    status       VARCHAR(16)  NOT NULL DEFAULT '待审核' COMMENT '待审核/已审核/已驳回',
    audit_remark VARCHAR(200) DEFAULT NULL COMMENT '审核意见（驳回原因，重新提交后清空）',
    audit_by     VARCHAR(20)  DEFAULT NULL COMMENT '最近一次审核人登录工号（历史数据为空）',
    audit_by_role VARCHAR(10) DEFAULT NULL COMMENT '最近一次审核人角色 hr/admin（历史数据可为空）',
    audit_time   DATETIME     DEFAULT NULL COMMENT '最近一次审核时间',
    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '填报时间',
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_achievement_emp (emp_no),
    INDEX idx_achievement_status (status),
    INDEX idx_achievement_status_audit (status, audit_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教科研成果表';

-- 17. 教科研成果附件表（PDF 资料，一个成果可多份）
DROP TABLE IF EXISTS t_achievement_file;
CREATE TABLE t_achievement_file (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '附件主键',
    achievement_id BIGINT       NOT NULL COMMENT '所属成果 t_achievement.id',
    file_name      VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_path      VARCHAR(64)  NOT NULL COMMENT '存储文件名（UUID.pdf）',
    file_size      BIGINT       DEFAULT 0 COMMENT '文件大小（字节）',
    create_time    DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    INDEX idx_af_achievement (achievement_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教科研成果附件表';

-- 18. 继续教育上报表
DROP TABLE IF EXISTS t_edu_record;
CREATE TABLE t_edu_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    emp_no        VARCHAR(20)  NOT NULL COMMENT '教师工号',
    content       VARCHAR(200) NOT NULL COMMENT '学习内容',
    platform      VARCHAR(100) NOT NULL COMMENT '平台/单位/机构',
    hours         DECIMAL(5,1) NOT NULL COMMENT '学时',
    hour_type     VARCHAR(10)  NOT NULL COMMENT '学时性质：公共/专业',
    mode          VARCHAR(10)  NOT NULL COMMENT '学习方式：线上/线下',
    status        VARCHAR(10)  NOT NULL DEFAULT '待审核' COMMENT '审核状态：待审核/已审核/已驳回',
    audit_remark  VARCHAR(200) DEFAULT NULL COMMENT '审核意见（驳回原因，重新提交后清空）',
    audit_by      VARCHAR(20)  DEFAULT NULL COMMENT '最近一次审核人登录工号（历史数据为空）',
    audit_by_role VARCHAR(10)  DEFAULT NULL COMMENT '最近一次审核人角色 hr/admin（历史数据可为空）',
    audit_time    DATETIME     DEFAULT NULL COMMENT '最近一次审核时间',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_emp_no (emp_no),
    KEY idx_status (status),
    KEY idx_edu_status_audit (status, audit_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '继续教育上报记录';

-- 19. 继续教育记录附件表（PDF 凭证）
DROP TABLE IF EXISTS t_edu_record_file;
CREATE TABLE t_edu_record_file (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    record_id   BIGINT       NOT NULL COMMENT '所属继续教育记录',
    file_name   VARCHAR(200) NOT NULL COMMENT '原始文件名',
    file_path   VARCHAR(200) NOT NULL COMMENT '磁盘存储文件名',
    file_size   BIGINT       NOT NULL COMMENT '文件大小（字节）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_record_id (record_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '继续教育记录 PDF 附件';

-- 20. 每月课时表（年度累计用于课时预警）
DROP TABLE IF EXISTS t_monthly_hours;
CREATE TABLE t_monthly_hours (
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

-- 21. 操作日志表（谁、何时、做了什么、结果如何）
DROP TABLE IF EXISTS t_operation_log;
CREATE TABLE t_operation_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     VARCHAR(64)  DEFAULT NULL COMMENT '登录工号',
    user_name   VARCHAR(64)  DEFAULT NULL COMMENT '操作人姓名',
    role        VARCHAR(20)  DEFAULT NULL COMMENT '角色：teacher/dept/hr/admin',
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

-- 22. 审核流水表（单级·人事终审的全量留痕）
--     业务表只存"最近一次审核人"，驳回→重提→再驳回的完整历史在这里追溯
DROP TABLE IF EXISTS t_audit_record;
CREATE TABLE t_audit_record (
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
