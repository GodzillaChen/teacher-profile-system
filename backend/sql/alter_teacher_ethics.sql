-- ============================================================
-- 教师表新增「师德师风」一票否决字段
-- @author skye17
-- 规则：师德师风维度满分 100 分——默认所有教师记 100 分；
--       一旦发生师德师风问题（ethics_issue=1），该维度一律记 0 分
-- ============================================================
USE teacher_photo;

ALTER TABLE t_teacher
    ADD COLUMN ethics_issue  TINYINT      NOT NULL DEFAULT 0 COMMENT '师德师风问题 0无/1有（有则师德师风维度记0分）' AFTER teacher_type,
    ADD COLUMN ethics_remark VARCHAR(200) DEFAULT NULL       COMMENT '师德师风问题说明' AFTER ethics_issue;

-- 基础数据规范化：师德师风维度统一为满分 100（存在问题的教师在业务层会被覆盖为 0）
UPDATE t_score SET score = 100 WHERE dim_name = '师德师风';
