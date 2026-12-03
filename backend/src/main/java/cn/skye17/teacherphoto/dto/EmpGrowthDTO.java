// @author skye17
// 教师个人成长分析 DTO：纵向趋势（本人综合分逐期）+ 全校 / 同入职年份对比 + 各维度环比变化
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class EmpGrowthDTO {

    private String empNo;
    private String name;

    /** 评价周期（升序），如 2024-2025-1 ~ 2025-2026-2 */
    private List<String> periods = new ArrayList<>();

    /** 本人综合分（五维平均，与 periods 对齐） */
    private List<Double> myTotal = new ArrayList<>();

    /** 全校平均综合分（与 periods 对齐） */
    private List<Double> schoolAvg = new ArrayList<>();

    /** 同入职年份教师平均综合分（与 periods 对齐） */
    private List<Double> sameYearAvg = new ArrayList<>();

    /** 各维度最新一期得分 + 相对上一期的变化量 */
    private List<DimGrowth> dims = new ArrayList<>();

    @Data
    public static class DimGrowth {
        private String dim;
        private Double latest;  // 最新一期得分
        private Double prev;    // 上一期得分（只有一期时为 null）
        private Double change;  // latest - prev（只有一期时为 null）
    }
}
