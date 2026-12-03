// @author skye17
// 教师培训画像聚合 DTO：一次请求返回画像页四个培训类页签所需的全部数据
// 为什么不拆成多个接口？这四个页签的数据都来自同一批培训记录，
// 一次查询 + 内存聚合比"每切一个页签就发一次请求"更省数据库连接，也避免页面闪烁
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class TrainingProfileDTO {

    /** 横轴年份标签，如 ["2024年","2025年"]（只出现有记录的年度，不硬凑三年） */
    private List<String> years;

    /** 每年获得学时（只统计已完成） */
    private List<BigDecimal> hourSeries;

    /** 每年获得学分（只统计已完成） */
    private List<BigDecimal> creditSeries;

    /** 每年完成培训项数（train_type=培训 且已完成） */
    private List<Integer> trainSeries;

    /** 每年完成课程门数（train_type=课程 且已完成） */
    private List<Integer> courseSeries;

    /** 左侧「培训概览」三个数字 */
    private Summary summary;

    /** 「学时汇总」四个统计卡 */
    private Hours hours;

    /** 各学时分类的年度进度（进度条） */
    private List<HourProgress> hourProgress;

    /** 学时分类汇总（饼图） */
    private List<CategoryHour> categories;

    /** 成长轨迹（最近几条培训记录，倒序） */
    private List<TimelineEvent> timeline;

    /** 继续教育学时（每年 90 学时，按公共/专业拆分，半年一次预警） */
    private Continuing continuing;

    /**
     * 继续教育学时规则：
     *   专业教师：每年 90 学时 = 公共 30 + 专业 60
     *   公共教师：每年 90 学时（全部计公共学时）
     *   半年一查：每年 1 月、7 月检查当年累计学时，低于 60 学时预警
     * 学时归类：公共 = 师德师风 + 教学能力；专业 = 企业实践 + 教研科研
     */
    @Data
    public static class Continuing {
        private Integer year;               // 统计年度
        private String teacherType;         // 专业教师 / 公共教师
        private BigDecimal totalTarget;     // 年度总目标（90）
        private BigDecimal totalDone;       // 当年已完成合计
        private Integer completionRate;     // 完成率 0~100
        private BigDecimal publicTarget;    // 公共学时目标（专业教师 30 / 公共教师 90）
        private BigDecimal publicDone;      // 已完成公共学时
        private BigDecimal majorTarget;     // 专业学时目标（专业教师 60 / 公共教师 0）
        private BigDecimal majorDone;       // 已完成专业学时
        private BigDecimal checkThreshold;  // 预警阈值（60 学时）
        private String checkPoint;          // 当前检查点，如 "2026年7月"
        private Boolean warning;            // 是否触发预警
        private String warningText;         // 预警文案
    }

    /** 培训概览：累计学时 / 参与项目数 / 完成率 */
    @Data
    public static class Summary {
        private BigDecimal totalHours;   // 累计获得学时
        private Integer projectCount;    // 参与培训项目数（含进行中）
        private Integer completionRate;  // 完成率百分比 0~100
    }

    /** 学时汇总：年度目标、已完成、完成率、累计 */
    @Data
    public static class Hours {
        private Integer year;             // 统计年度（取记录中最新的年度）
        private BigDecimal targetHours;   // 该年度目标学时
        private BigDecimal doneHours;     // 该年度已完成学时
        private Integer completionRate;   // 完成率百分比 0~100
        private BigDecimal totalHours;    // 累计学时（历年已完成）
    }

    /** 单分类学时进度 */
    @Data
    public static class HourProgress {
        private String name;       // 分类名称，如"师德师风"
        private BigDecimal done;   // 已完成学时
        private BigDecimal target; // 目标学时
    }

    /** 分类学时汇总项 */
    @Data
    public static class CategoryHour {
        private String name;
        private BigDecimal value;
    }

    /** 成长轨迹事件 */
    @Data
    public static class TimelineEvent {
        private String date;   // yyyy-MM
        private String title;  // 培训名称
        private String desc;   // 学时·学分·状态
        private String tag;    // 培训/课程/实践
    }
}
