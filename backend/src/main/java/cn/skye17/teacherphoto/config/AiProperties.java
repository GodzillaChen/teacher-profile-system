// @author skye17
// AI 能力点评配置项（对应 application.yml 中的 ai.* 节点）
// 两种模式：默认关闭大模型 -> 走规则引擎离线生成；配置 api-key 后 -> 走大模型生成
package cn.skye17.teacherphoto.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    /** 是否启用大模型模式（false 时一律走规则引擎，保证离线可用） */
    private boolean enabled = false;

    /** 大模型接口地址（OpenAI 兼容协议，如 https://api.deepseek.com） */
    private String baseUrl = "https://api.deepseek.com";

    /** API Key：为空则即使 enabled=true 也会回退规则模式 */
    private String apiKey = "";

    /** 模型名称 */
    private String model = "deepseek-chat";
}
