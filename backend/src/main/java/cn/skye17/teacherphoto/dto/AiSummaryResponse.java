// @author skye17
// AI 能力点评 - 返回结果
// mode 让前端能显示"这条点评是谁生成的"：rule=规则引擎（离线），llm=大模型
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.util.List;

@Data
public class AiSummaryResponse {

    private String mode;              // rule / llm
    private String overview;          // 总评（一段话）
    private List<String> strengths;   // 优势项
    private List<String> weaknesses;  // 短板项
    private List<String> suggestions; // 改进建议
}
