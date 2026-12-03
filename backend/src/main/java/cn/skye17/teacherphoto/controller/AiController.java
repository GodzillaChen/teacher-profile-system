// @author skye17
// 接口层：AI 能力点评
//   POST /api/ai/summary  请求体为教师五维得分，返回总评 + 优势 + 短板 + 建议
// 说明：这是"演示级"AI 接口——默认规则引擎离线生成，配置 ai.api-key 后自动切换为大模型
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.dto.AiChatRequest;
import cn.skye17.teacherphoto.dto.AiChatResponse;
import cn.skye17.teacherphoto.dto.AiSummaryRequest;
import cn.skye17.teacherphoto.dto.AiSummaryResponse;
import cn.skye17.teacherphoto.service.AiSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiSummaryService aiSummaryService;

    /**
     * 生成教师能力点评
     * 示例请求体：{ "empNo":"T002", "name":"周子墨", "dept":"数字信息与服务",
     *              "dimensions":[{"name":"教学实绩","score":85.2}, ...] }
     */
    @PostMapping("/summary")
    public Result<AiSummaryResponse> summary(@RequestBody AiSummaryRequest request) {
        return Result.ok(aiSummaryService.summarize(request));
    }

    /**
     * 对话式点评（页面「AI 智能点评」页签使用）
     * 请求体：{ "empNo":"T002", "name":"周子墨", "dimensions":[...],
     *          "history":[{"role":"user","content":"..."}], "question":"他的短板是什么？" }
     */
    @PostMapping("/chat")
    public Result<AiChatResponse> chat(@RequestBody AiChatRequest request) {
        return Result.ok(aiSummaryService.chat(request));
    }
}
