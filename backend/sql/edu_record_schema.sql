-- @author skye17
-- 继续教育记录表：教师手动上报（不同学习平台无法自动同步），提交 PDF 凭证后由二级权限审批
-- 学时性质：公共 / 专业；学习方式：线上 / 线下；状态：待审核 → 已审核
CREATE TABLE IF NOT EXISTS t_edu_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    emp_no        VARCHAR(20)  NOT NULL COMMENT '教师工号',
    content       VARCHAR(200) NOT NULL COMMENT '学习内容',
    platform      VARCHAR(100) NOT NULL COMMENT '平台/单位/机构',
    hours         DECIMAL(5,1) NOT NULL COMMENT '学时',
    hour_type     VARCHAR(10)  NOT NULL COMMENT '学时性质：公共/专业',
    mode          VARCHAR(10)  NOT NULL COMMENT '学习方式：线上/线下',
    status        VARCHAR(10)  NOT NULL DEFAULT '待审核' COMMENT '审核状态：待审核/已审核',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_emp_no (emp_no),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '继续教育上报记录';

-- 继续教育记录附件（PDF 凭证，一份记录至少一份）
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
