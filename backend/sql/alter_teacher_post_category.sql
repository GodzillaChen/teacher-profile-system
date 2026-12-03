-- ============================================================
-- 教师信息表新增「岗位大类 / 教师类型」两字段（幂等：已存在则忽略）
-- @author skye17
-- 口径：
--   岗位大类 post_category：专任教师 / 兼课教师（默认全部专任教师）
--   教师类型 teacher_type：公共教师 / 专业教师（公共基础 -> 公共教师，其余 -> 专业教师）
-- ============================================================
USE teacher_photo;

ALTER TABLE t_teacher ADD COLUMN post_category VARCHAR(10) DEFAULT NULL COMMENT '岗位大类 专任教师/兼课教师' AFTER employ_status;
ALTER TABLE t_teacher ADD COLUMN teacher_type VARCHAR(10) DEFAULT NULL COMMENT '教师类型 公共教师/专业教师' AFTER post_category;

UPDATE t_teacher SET post_category = '专任教师' WHERE post_category IS NULL OR post_category = '';
UPDATE t_teacher SET teacher_type = IF(dept = '公共基础', '公共教师', '专业教师') WHERE teacher_type IS NULL OR teacher_type = '';
