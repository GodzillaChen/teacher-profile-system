// @author skye17
// 继续教育记录附件（PDF 凭证），一份记录至少一份资料
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_edu_record_file")
public class EduRecordFile {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属继续教育记录 */
    private Long recordId;

    /** 原始文件名（下载时展示） */
    private String fileName;

    /** 磁盘存储文件名（UUID.pdf） */
    private String filePath;

    /** 文件大小（字节） */
    private Long fileSize;

    private LocalDateTime createTime;
}
