// @author skye17
// Spring Boot 启动入口：@SpringBootApplication = 自动装配 + 组件扫描 + 配置类
// 运行 main 方法即可启动内置 Tomcat（默认 8080 端口）
package cn.skye17.teacherphoto;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TeacherPhotoApplication {
    public static void main(String[] args) {
        SpringApplication.run(TeacherPhotoApplication.class, args);
    }
}
