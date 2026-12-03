// @author skye17
// 四维评分纯计算器：
//   只依赖教师档案 + 培训/成果/任务三组数据，不访问数据库、不依赖 Spring 容器业务逻辑，
//   因此可以直接 new 出来做单元测试。取数仍在 ScoreRuleServiceImpl 完成。
// 评分口径见 ScoreProperties（application.yml 的 app.score）。
package cn.skye17.teacherphoto.support;

import cn.skye17.teacherphoto.config.ScoreProperties;
import cn.skye17.teacherphoto.entity.Achievement;
import cn.skye17.teacherphoto.entity.PlanTask;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.Training;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ScoreCalculator {

    /** 维度名称（与 t_dimension 保持一致） */
    public static final String DIM_TEACHING = "教学实绩";
    public static final String DIM_RESEARCH = "科研产出";
    public static final String DIM_TEACHING_RESEARCH = "教研发展";
    public static final String DIM_GROWTH = "专业成长";

    private final ScoreProperties props;

    public ScoreCalculator(ScoreProperties props) {
        this.props = props;
    }

    /** 核心计算：四个维度一次算完，返回 维度 -> 分数（0~100，保留一位小数） */
    public Map<String, Double> compute(Teacher t, List<Training> trainings,
                                       List<Achievement> achievements, List<PlanTask> tasks) {
        Map<String, Double> map = new LinkedHashMap<>();
        if (t == null || t.getEmpNo() == null) {
            return map;
        }
        List<Training> tr = trainings == null ? List.of() : trainings;
        List<Achievement> ac = achievements == null ? List.of() : achievements;
        List<PlanTask> ta = tasks == null ? List.of() : tasks;

        // ---------- 公共取数 ----------
        double teachingHours = doneHours(tr, "教学能力");
        double researchStudyHours = doneHours(tr, "教研科研");
        double enterpriseHours = doneHours(tr, "企业实践");
        double totalDoneHours = tr.stream()
                .filter(this::isDone)
                .mapToDouble(x -> num(x.getHours()))
                .sum();

        int auditedTeaching = auditedCount(ac, "教学成果");
        int auditedTeachingResearch = auditedCount(ac, "教研成果");

        double taskRate = ta.isEmpty() ? 0
                : ta.stream().filter(x -> "已完成".equals(x.getStatus())).count() / (double) ta.size();

        // ---------- 教学实绩 ----------
        double teaching = props.getTeachingBase()
                + Math.min(teachingHours * props.getTeachingHoursPerUnit(), props.getTeachingHoursCap())
                + Math.min(auditedTeaching * props.getTeachingAchievementPerItem(), props.getTeachingAchievementCap())
                + (isBlank(t.getTeachCert()) ? 0 : props.getTeachCertBonus());

        // ---------- 科研产出 ----------
        double research = props.getResearchBase()
                + Math.min(achievementPoints(ac, "科研成果"), props.getResearchAchievementCap())
                + Math.min(researchStudyHours * props.getResearchStudyHoursPerUnit(), props.getResearchStudyHoursCap());

        // ---------- 教研发展 ----------
        double teachingResearch = props.getTeachingResearchBase()
                + Math.min(auditedTeachingResearch * props.getTeachingResearchPerItem(), props.getTeachingResearchCap())
                + Math.min(researchStudyHours * props.getTeachingResearchStudyHoursPerUnit(),
                           props.getTeachingResearchStudyHoursCap());

        // ---------- 专业成长 ----------
        double growth = props.getGrowthBase()
                + Math.min(totalDoneHours / props.getYearTargetHours() * props.getGrowthHoursWeight(),
                           props.getGrowthHoursWeight())
                + educationBonus(t.getEducation())
                + titleBonus(t.getTitle())
                + Math.min(enterpriseHours * props.getEnterpriseHoursPerUnit(), props.getEnterpriseHoursCap())
                + taskRate * props.getTaskRateWeight();

        map.put(DIM_TEACHING, clamp(teaching));
        map.put(DIM_RESEARCH, clamp(research));
        map.put(DIM_TEACHING_RESEARCH, clamp(teachingResearch));
        map.put(DIM_GROWTH, clamp(growth));
        return map;
    }

    /** 某分类下已完成培训的学时合计 */
    private double doneHours(List<Training> trainings, String category) {
        return trainings.stream()
                .filter(this::isDone)
                .filter(x -> category.equals(x.getCategory()))
                .mapToDouble(x -> num(x.getHours()))
                .sum();
    }

    /** 某大类下已审核成果数量 */
    private int auditedCount(List<Achievement> achievements, String category) {
        return (int) achievements.stream()
                .filter(a -> "已审核".equals(a.getStatus()) && category.equals(a.getCategory()))
                .count();
    }

    /** 某大类下已审核成果的加权得分（分类基础分 × 级别系数） */
    private double achievementPoints(List<Achievement> achievements, String category) {
        double sum = 0;
        for (Achievement a : achievements) {
            if (!"已审核".equals(a.getStatus()) || !category.equals(a.getCategory())) continue;
            double base = switch (a.getType() == null ? "" : a.getType()) {
                case "课题" -> 15;
                case "专利" -> 12;
                case "论文" -> 10;
                case "竞赛" -> 10;
                case "精品课" -> 8;
                default -> 6;
            };
            sum += base * levelFactor(a.getSubType());
        }
        return sum;
    }

    /** 级别系数：国家级 1.6 / 省级 1.4 / 市级 1.2 / 区级 1.1 / 校级及其它 1.0 */
    private double levelFactor(String subType) {
        if (subType == null) return 1.0;
        if (subType.contains("国家级")) return 1.6;
        if (subType.contains("省级")) return 1.4;
        if (subType.contains("市级")) return 1.2;
        if (subType.contains("区级")) return 1.1;
        return 1.0;
    }

    /** 学历加分 */
    private double educationBonus(String education) {
        if (education == null) return 0;
        if (education.contains("博士")) return 12;
        if (education.contains("硕士") || education.contains("研究生")) return 8;
        if (education.contains("本科")) return 4;
        return 0;
    }

    /** 职称加分 */
    private double titleBonus(String title) {
        if (title == null) return 0;
        if (title.contains("教授") && !title.contains("副教授")) return 15;
        if (title.contains("副教授")) return 10;
        if (title.contains("高级") || title.contains("小教高级")) return 8;
        if (title.contains("讲师") && !title.contains("助理")) return 7;
        if (title.contains("助理") || title.contains("助教")) return 4;
        return 0;
    }

    private boolean isDone(Training t) {
        return "已完成".equals(t.getStatus());
    }

    private double num(BigDecimal v) {
        return v == null ? 0 : v.doubleValue();
    }

    private double clamp(double v) {
        double x = Math.max(0, Math.min(100, v));
        return Math.round(x * 10) / 10.0;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
