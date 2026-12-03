// @author skye17
// AI 能力点评 - 对话请求
// 每次提问都带上教师档案、五维得分与最近几轮对话，让回答既贴合当前教师又能承接上下文
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.util.List;

@Data
public class AiChatRequest {

    private String empNo;       // 工号
    private String name;        // 姓名
    private String dept;        // 部门
    private String title;       // 职称
    private Integer teachYears; // 教龄

    /** 各维度得分（与画像页雷达图一致） */
    private List<AiSummaryRequest.DimensionScore> dimensions;

    /** 历史对话（仅大模型模式使用，按时间正序） */
    private List<Message> history;

    /** 本次提问内容 */
    private String question;

    @Data
    public static class Message {
        private String role;    // user=用户提问 / assistant=AI 回答
        private String content; // 消息正文
    }
}
