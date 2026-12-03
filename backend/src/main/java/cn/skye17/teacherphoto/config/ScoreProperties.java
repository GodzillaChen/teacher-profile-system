// @author skye17
// 评分规则配置项（对应 application.yml 的 app.score）
// 所有分值、系数、阈值集中在这里，调整评分口径不再改 Java 代码；
// 字段默认值与历史硬编码值保持一致，配置缺省时行为不变。
package cn.skye17.teacherphoto.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.score")
public class ScoreProperties {

    /** 专业成长维度折算完成率的年度目标学时 */
    private double yearTargetHours = 72;

    // ---------- 教学实绩 ----------
    private double teachingBase = 60;
    /** 教学能力类培训每学时加分 */
    private double teachingHoursPerUnit = 0.5;
    private double teachingHoursCap = 25;
    /** 已审核教学成果每项加分 */
    private double teachingAchievementPerItem = 6;
    private double teachingAchievementCap = 15;
    /** 持教师资格证加分 */
    private double teachCertBonus = 5;

    // ---------- 科研产出 ----------
    private double researchBase = 62;
    /** 已审核科研成果加权分封顶 */
    private double researchAchievementCap = 30;
    /** 教研科研类培训每学时加分 */
    private double researchStudyHoursPerUnit = 0.3;
    private double researchStudyHoursCap = 8;

    // ---------- 教研发展 ----------
    private double teachingResearchBase = 62;
    private double teachingResearchPerItem = 8;
    private double teachingResearchCap = 28;
    /** 教研科研类培训每学时加分（教研发展维度） */
    private double teachingResearchStudyHoursPerUnit = 0.4;
    private double teachingResearchStudyHoursCap = 10;

    // ---------- 专业成长 ----------
    private double growthBase = 50;
    /** 年度学时完成率折算的最高加分 */
    private double growthHoursWeight = 30;
    /** 企业实践每学时加分 */
    private double enterpriseHoursPerUnit = 0.15;
    private double enterpriseHoursCap = 12;
    /** 计划任务完成率折算的最高加分 */
    private double taskRateWeight = 10;

    // ---------- 等级 / 预警阈值（部门统计与教师端共用） ----------
    /** 优秀线 */
    private double excellentThreshold = 85;
    /** 达标线 */
    private double passThreshold = 70;
    /** 单维预警线（低于该值记中度/重度预警） */
    private double warningThreshold = 60;
    /** 轻度预警上限（综合分在 passThreshold ~ lightWarningThreshold 之间） */
    private double lightWarningThreshold = 75;
}
