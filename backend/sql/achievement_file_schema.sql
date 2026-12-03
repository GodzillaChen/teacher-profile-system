-- @author skye17
-- 教科研成果附件表：教师填报成果时上传的 PDF 资料（一个成果可多份，新增时必填≥1份）
-- 文件实体存到服务器磁盘（app.upload-dir/achievement/），本表只记元数据
CREATE TABLE IF NOT EXISTS t_achievement_file (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '附件主键',
    achievement_id BIGINT       NOT NULL COMMENT '所属成果 t_achievement.id',
    file_name      VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_path      VARCHAR(64)  NOT NULL COMMENT '存储文件名（UUID.pdf）',
    file_size      BIGINT       DEFAULT 0 COMMENT '文件大小（字节）',
    create_time    DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    INDEX idx_af_achievement (achievement_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教科研成果附件表';
