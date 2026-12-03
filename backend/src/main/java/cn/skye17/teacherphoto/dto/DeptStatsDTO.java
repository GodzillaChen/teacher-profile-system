// @author skye17
// 部门统计聚合 DTO：部门端四个页面（大盘/预警/短板/导出）共用的一个数据包
// 一次接口返回部门维度对比、等级分布、预警清单和教师明细，
// 前端各页面各取所需，避免每个页面各调一堆接口
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.util.List;

@Data
public class DeptStatsDTO {

    /** 部门名称 */
    private String dept;

    /** 本部门教师数 */
    private long teacherCount;

    /** 全校教师数（算占比、对比用） */
    private long schoolTeacherCount;

    /** 达标人数（综合分 >= 70） */
    private long passCount;

    /** 优秀人数（综合分 >= 85） */
    private long excellentCount;

    /** 重度预警人数（任一维度 < 60） */
    private int heavy;

    /** 中度预警人数（任一维度 60~70） */
    private int medium;

    /** 轻度预警人数（综合分 70~75） */
    private int light;

    /** 五维平均分：本部门 vs 全校（雷达图/柱状图数据源） */
    private List<DimScore> avgScores;

    /** 本部门预警教师清单（预警页表格数据源） */
    private List<WarnTeacher> warnTeachers;

    /** 本部门教师明细（含综合分与等级，报表导出用） */
    private List<TeacherRow> teachers;

    /** 单个维度的平均分对比 */
    @Data
    public static class DimScore {
        private String dim;
        private Double deptAvg;
        private Double schoolAvg;
    }

    /** 预警教师：等级 + 触发的维度原因 */
    @Data
    public static class WarnTeacher {
        private String empNo;
        private String name;
        private String title;
        /** 等级标识：heavy 重度 / medium 中度 / light 轻度（前端映射为文案与颜色） */
        private String level;
        /** 触发预警的原因列表，如 ["科研产出 56.8分"] */
        private List<String> reasons;
        /** 综合分（五维平均） */
        private Double total;
    }

    /** 教师明细行（历史档案/报表导出页表格数据源） */
    @Data
    public static class TeacherRow {
        private String empNo;
        private String name;
        /** 所属部门（历史档案页校级视角按部门筛选展示用） */
        private String dept;
        private String title;
        private Integer teachYears;
        private String education;
        private Double total;
        /** 等级文案：优秀 / 良好 / 待提升 */
        private String level;
    }
}
