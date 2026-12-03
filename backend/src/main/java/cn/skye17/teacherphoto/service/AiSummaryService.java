// @author skye17
// AI 能力点评 - 业务层接口
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.dto.AiChatRequest;
import cn.skye17.teacherphoto.dto.AiChatResponse;
import cn.skye17.teacherphoto.dto.AiSummaryRequest;
import cn.skye17.teacherphoto.dto.AiSummaryResponse;

public interface AiSummaryService {

    /**
     * 生成教师能力点评
     * 规则：配置了 api-key 且 enabled=true 时调用大模型，任何异常自动回退规则引擎，
     * 保证"没网 / 没配额"时页面依然有结果，不会空白报错
     */
    AiSummaryResponse summarize(AiSummaryRequest request);

    /**
     * 对话式点评：围绕某位教师的能力画像自由提问
     * 规则模式按关键词路由到"优势/短板/建议/得分/某维度"等答案；
     * 大模型模式带上教师数据与最近几轮对话，支持多轮追问
     */
    AiChatResponse chat(AiChatRequest request);
}
