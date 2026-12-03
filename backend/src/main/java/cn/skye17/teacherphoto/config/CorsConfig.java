// @author skye17
// 跨域配置：前端 Vite 开发服务器跑在 http://localhost:5173，
// 后端接口在 http://localhost:8080，浏览器同源策略会拦截跨端口请求，
// 必须在后端明确"允许 5173 来源访问"，前端才能直接调用（也可以用 Vite 代理替代，二选一）
package cn.skye17.teacherphoto.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Configuration
public class CorsConfig {

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.addAllowedOriginPattern("*"); // 允许所有来源（教学演示用；上生产应改为具体域名）
        config.addAllowedHeader("*");        // 允许所有请求头
        config.addAllowedMethod("*");        // 允许 GET/POST/PUT/DELETE 等所有方法

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config); // 对所有接口生效
        return new CorsFilter(source);
    }
}
