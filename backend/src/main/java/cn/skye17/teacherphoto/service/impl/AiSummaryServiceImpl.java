// @author skye17
// AI 能力点评 - 业务实现
// 两种模式：
//   规则模式（默认）：按"平均分/维度高低/预警阈值"套用模板生成，离线、毫秒级、结果稳定
//   大模型模式：配置 ai.api-key 后调用 OpenAI 兼容接口，措辞更自然；任何异常自动回退规则模式
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.config.AiProperties;
import cn.skye17.teacherphoto.dto.AiChatRequest;
import cn.skye17.teacherphoto.dto.AiChatResponse;
import cn.skye17.teacherphoto.dto.AiSummaryRequest;
import cn.skye17.teacherphoto.dto.AiSummaryResponse;
import cn.skye17.teacherphoto.service.AiSummaryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiSummaryServiceImpl implements AiSummaryService {

    private static final Logger log = LoggerFactory.getLogger(AiSummaryServiceImpl.class);

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    /** 各维度对应的改进建议（规则模式使用；大模型模式也会把它作为参考素材写进提示词） */
    private static final Map<String, String> ADVICE = new LinkedHashMap<>();

    static {
        ADVICE.put("教学实绩", "打磨课堂设计，参与校级公开课与教学比赛，沉淀可复用的教学案例");
        ADVICE.put("科研产出", "从校级课题与教学论文起步，每学年至少产出 1 项成果，循序渐进");
        ADVICE.put("教研发展", "主动参与集体备课与课题研讨，每学期完成 1 篇教学反思或教研总结");
        ADVICE.put("专业成长", "制定年度成长计划，参加企业实践与技能培训，逐步考取职业资格证");
        ADVICE.put("师德师风", "坚持师德专题学习与课程思政实践，发挥示范引领作用");
    }

    @Override
    public AiSummaryResponse summarize(AiSummaryRequest request) {
        validate(request);
        // 未开启大模型（或没配 Key）时直接走规则模式
        if (aiProperties.isEnabled() && !isBlank(aiProperties.getApiKey())) {
            try {
                return callLlm(request);
            } catch (Exception e) {
                // 网络异常、超时、模型返回格式异常等：降级为规则模式，保证前端总有结果
                log.warn("大模型点评生成失败，已自动回退规则引擎：{}", e.getMessage());
            }
        }
        return buildByRule(request);
    }

    @Override
    public AiChatResponse chat(AiChatRequest request) {
        if (request == null || request.getDimensions() == null || request.getDimensions().isEmpty()) {
            throw new IllegalArgumentException("缺少维度得分数据，无法进行点评对话");
        }
        if (isBlank(request.getQuestion())) {
            throw new IllegalArgumentException("提问内容不能为空");
        }
        if (aiProperties.isEnabled() && !isBlank(aiProperties.getApiKey())) {
            try {
                return callLlmChat(request);
            } catch (Exception e) {
                log.warn("大模型对话生成失败，已自动回退规则引擎：{}", e.getMessage());
            }
        }
        return ruleChat(request);
    }

    /** 参数校验：没有维度得分就无从点评，直接抛业务异常（由全局异常处理器转成 code=400） */
    private void validate(AiSummaryRequest request) {
        if (request == null || request.getDimensions() == null || request.getDimensions().isEmpty()) {
            throw new IllegalArgumentException("缺少维度得分数据，无法生成点评");
        }
    }

    // ==================== 模式一：规则引擎 ====================

    private AiSummaryResponse buildByRule(AiSummaryRequest req) {
        List<AiSummaryRequest.DimensionScore> list = req.getDimensions();
        double avg = list.stream().mapToDouble(d -> safe(d.getScore())).average().orElse(0);
        AiSummaryRequest.DimensionScore top = list.stream()
                .max(Comparator.comparingDouble(d -> safe(d.getScore()))).orElse(null);
        AiSummaryRequest.DimensionScore low = list.stream()
                .min(Comparator.comparingDouble(d -> safe(d.getScore()))).orElse(null);

        AiSummaryResponse resp = new AiSummaryResponse();
        resp.setMode("rule");
        resp.setOverview(String.format(
                "%s五维能力平均得分 %.1f 分，整体处于「%s」水平。%s（%.1f 分）表现最突出，%s（%.1f 分）相对薄弱，建议围绕短板维度做定向提升。",
                who(req), avg, level(avg),
                top == null ? "-" : top.getName(), top == null ? 0 : safe(top.getScore()),
                low == null ? "-" : low.getName(), low == null ? 0 : safe(low.getScore())));

        // ---------- 优势项：80 分以上为亮点 ----------
        List<String> strengths = list.stream()
                .filter(d -> safe(d.getScore()) >= 80)
                .map(d -> String.format("%s（%.1f 分）优势明显，可作为个人画像的亮点维度", d.getName(), safe(d.getScore())))
                .collect(Collectors.toList());
        if (strengths.isEmpty()) {
            strengths.add("各维度发展相对均衡，暂无明显优势维度，可继续稳中有进");
        }

        // ---------- 短板项：60 分以下为明显短板（接近三级预警线），60~70 为有待提升 ----------
        List<String> weaknesses = new ArrayList<>();
        for (AiSummaryRequest.DimensionScore d : list) {
            double s = safe(d.getScore());
            if (s < 60) {
                weaknesses.add(String.format("%s（%.1f 分）存在明显短板，已接近预警线", d.getName(), s));
            } else if (s < 70) {
                weaknesses.add(String.format("%s（%.1f 分）有待提升，尚未达到良好水平", d.getName(), s));
            }
        }
        if (weaknesses.isEmpty()) {
            weaknesses.add("暂无明显短板维度，保持当前发展节奏即可");
        }

        // ---------- 改进建议：取分数最低的两项，套用维度建议库 ----------
        List<String> suggestions = list.stream()
                .sorted(Comparator.comparingDouble(d -> safe(d.getScore())))
                .limit(2)
                .map(d -> ADVICE.getOrDefault(d.getName(), "围绕" + d.getName() + "制定阶段性提升计划，明确可量化的目标"))
                .collect(Collectors.toList());
        suggestions.add("每学期对照五维画像复盘一次，把改进目标写入个人成长计划，形成闭环");

        resp.setStrengths(strengths);
        resp.setWeaknesses(weaknesses);
        resp.setSuggestions(suggestions);
        return resp;
    }

    // ==================== 对话模式：规则引擎 ====================

    /**
     * 规则模式下的"对话"：先复用结构化点评结果，再按提问关键词挑出对应部分组织成自然语言。
     * 并不做语义理解，但覆盖了演示中最常问的几类问题（优势 / 短板 / 建议 / 得分 / 单维度）。
     */
    private AiChatResponse ruleChat(AiChatRequest req) {
        AiSummaryRequest summaryReq = new AiSummaryRequest();
        summaryReq.setEmpNo(req.getEmpNo());
        summaryReq.setName(req.getName());
        summaryReq.setDept(req.getDept());
        summaryReq.setTitle(req.getTitle());
        summaryReq.setTeachYears(req.getTeachYears());
        summaryReq.setDimensions(req.getDimensions());
        AiSummaryResponse base = buildByRule(summaryReq);

        String q = req.getQuestion();
        String answer;
        if (hit(q, "短板", "不足", "薄弱", "弱项", "问题", "差")) {
            answer = "短板方面：" + String.join("；", base.getWeaknesses())
                    + "。建议优先从最低分维度入手，逐步补齐。";
        } else if (hit(q, "优势", "亮点", "强项", "突出", "擅长")) {
            answer = "优势方面：" + String.join("；", base.getStrengths())
                    + "。可以让其多承担相关任务，发挥示范作用。";
        } else if (hit(q, "得分", "分数", "各项", "平均", "多少")) {
            // 得分类问题优先判断：避免"得分如何"被后面的"如何"误判成求建议
            answer = "各维度得分：" + scoreText(req.getDimensions()) + "，平均 "
                    + String.format("%.1f", avgOf(req.getDimensions())) + " 分。";
        } else if (matchDimension(q, req.getDimensions()) != null) {
            // 问题里直接提到某个维度名（如"教学实绩怎么样"）：单维度作答
            AiSummaryRequest.DimensionScore dim = matchDimension(q, req.getDimensions());
            answer = String.format("%s得分 %.1f 分，%s。", dim.getName(), safe(dim.getScore()),
                    ADVICE.getOrDefault(dim.getName(), "建议结合日常考核持续观察"));
        } else if (hit(q, "建议", "提升", "改进", "如何", "怎么", "办法", "方向")) {
            answer = "改进建议：" + String.join("；", base.getSuggestions()) + "。";
        } else {
            // 兜底：给总评，并提示能问哪些问题，避免"答非所问"的空白感
            answer = base.getOverview() + " 你可以继续问：优势、短板、改进建议、各项得分，或直接问某个维度。";
        }

        AiChatResponse resp = new AiChatResponse();
        resp.setMode("rule");
        resp.setAnswer(answer);
        return resp;
    }

    /** 关键词命中判断（规则模式用） */
    private boolean hit(String question, String... keywords) {
        if (question == null) return false;
        for (String k : keywords) {
            if (question.contains(k)) return true;
        }
        return false;
    }

    /** 在各维度得分里找问题中提到的维度名 */
    private AiSummaryRequest.DimensionScore matchDimension(String question,
                                                           List<AiSummaryRequest.DimensionScore> list) {
        for (AiSummaryRequest.DimensionScore d : list) {
            if (d.getName() != null && question.contains(d.getName())) return d;
        }
        return null;
    }

    /** "教学实绩 78.4 分、科研产出 85.2 分"这样的得分串 */
    private String scoreText(List<AiSummaryRequest.DimensionScore> list) {
        return list.stream()
                .map(d -> String.format("%s %.1f 分", d.getName(), safe(d.getScore())))
                .collect(Collectors.joining("、"));
    }

    private double avgOf(List<AiSummaryRequest.DimensionScore> list) {
        return list.stream().mapToDouble(d -> safe(d.getScore())).average().orElse(0);
    }

    // ==================== 模式二：大模型 ====================

    private AiSummaryResponse callLlm(AiSummaryRequest req) throws Exception {
        RestClient client = RestClient.builder().baseUrl(aiProperties.getBaseUrl()).build();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", aiProperties.getModel());
        body.put("temperature", 0.3); // 温度低一些，点评更稳定、少发挥
        body.put("messages", List.of(
                Map.of("role", "system", "content",
                        "你是一名职业教育教师发展评价专家，擅长用简洁、客观、可操作的语言总结教师能力画像。只输出 JSON，不要输出解释文字或代码块标记。"),
                Map.of("role", "user", "content", buildPrompt(req))
        ));

        String raw = client.post()
                .uri("/v1/chat/completions")
                .header("Authorization", "Bearer " + aiProperties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        // OpenAI 兼容响应：choices[0].message.content 就是模型输出的字符串
        String content = objectMapper.readTree(raw).at("/choices/0/message/content").asText("");
        // 有些模型会包一层 ```json ```，去掉后再解析
        content = content.replace("```json", "").replace("```", "").trim();

        AiSummaryResponse resp = objectMapper.readValue(content, AiSummaryResponse.class);
        resp.setMode("llm");
        if (isBlank(resp.getOverview()) || resp.getStrengths() == null || resp.getSuggestions() == null) {
            throw new IllegalStateException("大模型返回内容不完整");
        }
        return resp;
    }

    /** 大模型对话：把教师档案与得分作为系统上下文，携带最近几轮对话实现多轮追问 */
    private AiChatResponse callLlmChat(AiChatRequest req) throws Exception {
        RestClient client = RestClient.builder().baseUrl(aiProperties.getBaseUrl()).build();

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", buildChatSystemPrompt(req)));

        // 只带最近 6 条历史：既保留上下文，又避免请求体随对话轮次无限增长
        List<AiChatRequest.Message> history = req.getHistory();
        if (history != null && !history.isEmpty()) {
            int from = Math.max(0, history.size() - 6);
            for (AiChatRequest.Message m : history.subList(from, history.size())) {
                if (!isBlank(m.getRole()) && !isBlank(m.getContent())) {
                    messages.add(Map.of("role", m.getRole(), "content", m.getContent()));
                }
            }
        }
        messages.add(Map.of("role", "user", "content", req.getQuestion()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", aiProperties.getModel());
        body.put("temperature", 0.5);
        body.put("messages", messages);

        String raw = client.post()
                .uri("/v1/chat/completions")
                .header("Authorization", "Bearer " + aiProperties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        String answer = objectMapper.readTree(raw).at("/choices/0/message/content").asText("");
        if (isBlank(answer)) {
            throw new IllegalStateException("大模型返回内容为空");
        }

        AiChatResponse resp = new AiChatResponse();
        resp.setMode("llm");
        resp.setAnswer(answer.trim());
        return resp;
    }

    /** 对话模式系统提示词：把教师数据固定进上下文，约束模型不编造分数 */
    private String buildChatSystemPrompt(AiChatRequest req) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是职业教育教师数字画像系统的 AI 助手，只回答与当前教师能力画像相关的问题。\n");
        sb.append("当前教师：").append(isBlank(req.getName()) ? "该教师" : req.getName() + "老师");
        List<String> meta = new ArrayList<>();
        if (!isBlank(req.getDept())) meta.add(req.getDept());
        if (!isBlank(req.getTitle())) meta.add(req.getTitle());
        if (!meta.isEmpty()) sb.append("（").append(String.join(" · ", meta)).append("）");
        if (req.getTeachYears() != null) sb.append("，教龄 ").append(req.getTeachYears()).append(" 年");
        sb.append("\n各维度得分（满分 100）：\n");
        for (AiSummaryRequest.DimensionScore d : req.getDimensions()) {
            sb.append("- ").append(d.getName()).append("：")
                    .append(String.format("%.1f", safe(d.getScore()))).append(" 分\n");
        }
        sb.append("回答要求：中文，150 字以内；直接自然地给出判断和理由，把分数融进句子，")
                .append("不要写\"结论\"\"依据\"\"分析\"这类小标题或前缀；只能引用上面给出的分数，不要编造数据；")
                .append("与教师画像无关的问题礼貌拒答，并引导到优势、短板、改进建议等方向。");
        return sb.toString();
    }

    /** 组装提示词：把教师信息 + 各维度得分 + 输出格式要求写清楚，减少模型自由发挥 */
    private String buildPrompt(AiSummaryRequest req) {
        StringBuilder sb = new StringBuilder();
        sb.append("请根据以下教师的能力画像得分，写一段能力总结。\n");
        sb.append("教师：").append(who(req));
        if (req.getTeachYears() != null) {
            sb.append("，教龄 ").append(req.getTeachYears()).append(" 年");
        }
        sb.append("\n各维度得分（满分 100）：\n");
        for (AiSummaryRequest.DimensionScore d : req.getDimensions()) {
            sb.append("- ").append(d.getName()).append("：")
                    .append(String.format("%.1f", safe(d.getScore()))).append(" 分\n");
        }
        sb.append("\n要求：overview 为 80 字以内总评；strengths 2~3 条；weaknesses 1~3 条；")
                .append("suggestions 3 条且每条 30 字以内、可执行。\n");
        sb.append("输出 JSON：{\"overview\":\"...\",\"strengths\":[\"...\"],\"weaknesses\":[\"...\"],\"suggestions\":[\"...\"]}");
        return sb.toString();
    }

    // ==================== 小工具 ====================

    /** 拼接教师称呼：有部门/职称时带括号补充 */
    private String who(AiSummaryRequest req) {
        String name = isBlank(req.getName()) ? "该教师" : req.getName() + "老师";
        List<String> meta = new ArrayList<>();
        if (!isBlank(req.getDept())) meta.add(req.getDept());
        if (!isBlank(req.getTitle())) meta.add(req.getTitle());
        return meta.isEmpty() ? name : name + "（" + String.join(" · ", meta) + "）";
    }

    /** 平均分档位：与页面图表的能力等级口径保持一致 */
    private String level(double avg) {
        if (avg >= 85) return "优秀";
        if (avg >= 75) return "良好";
        if (avg >= 60) return "合格";
        return "待提升";
    }

    private double safe(Double v) {
        return v == null ? 0 : v;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
