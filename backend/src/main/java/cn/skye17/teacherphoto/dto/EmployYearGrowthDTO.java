// @author skye17
// 全校横向对比 DTO：按入职年份分组，比较各年份教师最新一期的综合平均分与各维度平均分
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class EmployYearGrowthDTO {

    /** 入职年份（升序），如 [2024, 2025, 2026] */
    private List<Integer> years = new ArrayList<>();

    /** 各入职年份教师数（与 years 对齐） */
    private List<Integer> counts = new ArrayList<>();

    /** 各入职年份综合平均分（五维平均，与 years 对齐） */
    private List<Double> avgTotal = new ArrayList<>();

    /** 各维度按入职年份的平均分（用于分组柱状图） */
    private List<DimYear> dims = new ArrayList<>();

    @Data
    public static class DimYear {
        private String dim;
        private List<Double> values = new ArrayList<>(); // 与 years 对齐
    }
}
