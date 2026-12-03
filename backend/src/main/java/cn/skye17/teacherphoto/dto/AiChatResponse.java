// @author skye17
// AI 能力点评 - 对话响应
// mode 标明本次回答由谁生成：rule=规则引擎（离线关键词路由），llm=大模型
package cn.skye17.teacherphoto.dto;

import lombok.Data;

@Data
public class AiChatResponse {

    private String mode;   // rule / llm
    private String answer; // 回答正文
}
