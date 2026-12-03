// @author skye17
// AI 能力点评 - 请求参数
// 由前端把当前画像页的五维得分与教师基本信息一并提交，后端只负责"生成点评文字"，不落库
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.util.List;

@Data
public class AiSummaryRequest {

    private String empNo;       // 工号
    private String name;        // 姓名
    private String dept;        // 部门
    private String title;       // 职称
    private Integer teachYears; // 教龄

    /** 五维（或任意维度）得分列表：维度名称 + 得分（0~100） */
    private List<DimensionScore> dimensions;

    @Data
    public static class DimensionScore {
        private String name;  // 维度名称，如"教学实绩"
        private Double score; // 得分
    }
}
