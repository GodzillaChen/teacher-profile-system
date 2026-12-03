// @author skye17
// 教科研成果附件实体：与 t_achievement_file 表一一对应
// 文件实体存磁盘（app.upload-dir/achievement/），本实体只存元数据与存储文件名
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_achievement_file")
public class AchievementFile {

    /** 主键，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属成果主键（t_achievement.id） */
    private Long achievementId;

    /** 原始文件名（用于展示与下载时命名） */
    private String fileName;

    /** 存储文件名（UUID.pdf，放在 app.upload-dir/achievement/ 目录下） */
    private String filePath;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 上传时间 */
    private LocalDateTime createTime;
}
