-- @author skye17
-- 教科研成果表：教师端「教科研」填报 + 部门/校级审核
-- 分类体系：category 大类（教学成果/科研成果/教研成果）
--           type 分类（课题/论文/专利/竞赛/精品课/其他）
--           sub_type 细分（课题：校级/区级/市级/省级/国家级课题；竞赛：个人竞赛/带学生竞赛；其余为空）
-- 执行方式（服务器）：mysql < achievement_schema.sql（库内 t_achievement 不存在时建表，可重复执行）

CREATE TABLE IF NOT EXISTS t_achievement (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    emp_no       VARCHAR(32)  NOT NULL COMMENT '教师工号 t_teacher.emp_no',
    category     VARCHAR(32)  NOT NULL COMMENT '大类：教学成果/科研成果/教研成果',
    type         VARCHAR(32)  NOT NULL COMMENT '分类：课题/论文/专利/竞赛/精品课/其他',
    sub_type     VARCHAR(32)  DEFAULT NULL COMMENT '细分：课题级别或竞赛类型，其余分类为空',
    title        VARCHAR(255) NOT NULL COMMENT '成果名称',
    content      TEXT COMMENT '成果内容（选填）',
    achieve_date VARCHAR(16)  DEFAULT NULL COMMENT '获得时间（yyyy-MM）',
    status       VARCHAR(16)  NOT NULL DEFAULT '待审核' COMMENT '待审核/已审核',
    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '填报时间',
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_achievement_emp (emp_no),
    INDEX idx_achievement_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教科研成果表';
