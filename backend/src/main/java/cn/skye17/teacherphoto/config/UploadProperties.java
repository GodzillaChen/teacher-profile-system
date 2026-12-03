// @author skye17
// 文件上传配置项（对应 application.yml 中的 app.upload-dir）
// 成果 PDF 资料等文件统一存到该目录下，按类型分子目录（achievement/）
package cn.skye17.teacherphoto.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class UploadProperties {

    /** 上传文件根目录（默认 ./uploads；生产用环境变量 UPLOAD_DIR 指定绝对路径） */
    private String uploadDir = "./uploads";
}
