-- @author skye17
-- 每月课时表：一位教师每自然月一条，年度累计用于课时预警
-- 预警规则：专任教师年度累计 < 200 课时；兼课教师 < 60 课时
USE teacher_photo;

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

-- 初始化 2026 年 1~11 月演示数据（专任教师月均约 19 课时、兼课教师约 6 课时）
INSERT INTO t_monthly_hours (emp_no, year, month, hours)
SELECT t.emp_no, 2026, m.month,
       CASE WHEN t.post_category = '兼课教师' THEN 5.5 ELSE 18.5 END + ((t.id + m.month) % 4) * 0.5
FROM t_teacher t
CROSS JOIN (
    SELECT 1 AS month UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
    UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8
    UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11
) m
WHERE NOT EXISTS (
    SELECT 1 FROM t_monthly_hours h
    WHERE h.emp_no = t.emp_no AND h.year = 2026 AND h.month = m.month
);
