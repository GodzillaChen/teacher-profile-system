// @author skye17
// ScoreCalculator 单元测试：验证评分口径的基线、封顶、加权与学历职称加分。
// 纯计算器不依赖 Spring / 数据库，直接 new 出来即可测试。
package cn.skye17.teacherphoto.support;

import cn.skye17.teacherphoto.config.ScoreProperties;
import cn.skye17.teacherphoto.entity.Achievement;
import cn.skye17.teacherphoto.entity.PlanTask;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.Training;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreCalculatorTest {

    private final ScoreCalculator calculator = new ScoreCalculator(new ScoreProperties());

    @Test
    @DisplayName("无业务数据时返回四维基础分（含学历职称加分）")
    void emptyDataUsesBaseScores() {
        Teacher teacher = teacher("本科", "讲师");
        Map<String, Double> scores = calculator.compute(teacher, List.of(), List.of(), List.of());

        assertEquals(4, scores.size());
        assertEquals(60.0, scores.get(ScoreCalculator.DIM_TEACHING));
        assertEquals(62.0, scores.get(ScoreCalculator.DIM_RESEARCH));
        assertEquals(62.0, scores.get(ScoreCalculator.DIM_TEACHING_RESEARCH));
        // 50 基础 + 本科 4 + 讲师 7
        assertEquals(61.0, scores.get(ScoreCalculator.DIM_GROWTH));
    }

    @Test
    @DisplayName("培训学时按系数加分并按封顶截断")
    void trainingHoursAreCapped() {
        List<Training> trainings = List.of(
                training("教学能力", 100),
                training("教研科研", 100),
                training("企业实践", 100)
        );
        Map<String, Double> scores = calculator.compute(teacher("本科", "讲师"), trainings, List.of(), List.of());

        // 教学 60 + min(50,25) = 85；科研 62 + min(30,8) = 70；教研 62 + min(40,10) = 72
        assertEquals(85.0, scores.get(ScoreCalculator.DIM_TEACHING));
        assertEquals(70.0, scores.get(ScoreCalculator.DIM_RESEARCH));
        assertEquals(72.0, scores.get(ScoreCalculator.DIM_TEACHING_RESEARCH));
        // 成长 50 + 30(学时满额) + 4 + 7 + min(15,12) = 103 → 封顶 100
        assertEquals(100.0, scores.get(ScoreCalculator.DIM_GROWTH));
    }

    @Test
    @DisplayName("已审核成果按分类基础分×级别系数加权")
    void achievementsAreWeighted() {
        List<Achievement> achievements = List.of(
                achievement("教学成果", "课题", "国家级课题"),
                achievement("教学成果", "论文", null),
                achievement("科研成果", "论文", "省级"),
                achievement("科研成果", "论文", "省级"),
                achievement("教研成果", "课题", "市级课题")
        );
        // 上面多放了一条未审核成果，验证未审核不计分
        Achievement pending = achievement("科研成果", "课题", "国家级课题");
        pending.setStatus("待审核");
        List<Achievement> all = new ArrayList<>(achievements);
        all.add(pending);

        Map<String, Double> scores = calculator.compute(teacher("硕士", "副教授"), List.of(), all, List.of());

        // 教学：60 + min(2×6,15) = 72（论文无级别系数 1.0）
        assertEquals(72.0, scores.get(ScoreCalculator.DIM_TEACHING));
        // 科研：62 + min(10×1.4×2,30) = 90（待审核那条不计）
        assertEquals(90.0, scores.get(ScoreCalculator.DIM_RESEARCH));
        // 教研：62 + min(8,28) = 70
        assertEquals(70.0, scores.get(ScoreCalculator.DIM_TEACHING_RESEARCH));
        // 成长：50 + 0 + 硕士 8 + 副教授 10 = 68
        assertEquals(68.0, scores.get(ScoreCalculator.DIM_GROWTH));
    }

    @Test
    @DisplayName("计划任务完成率影响专业成长")
    void taskRateAffectsGrowth() {
        List<PlanTask> tasks = List.of(task("已完成"), task("进行中"));
        Map<String, Double> scores = calculator.compute(teacher("本科", "讲师"), List.of(), List.of(), tasks);

        // 50 + 0 + 4 + 7 + 50%×10 = 66
        assertEquals(66.0, scores.get(ScoreCalculator.DIM_GROWTH));
    }

    @Test
    @DisplayName("分数始终落在 0~100 区间")
    void scoresAreClamped() {
        List<Training> trainings = List.of(training("教学能力", 999), training("教研科研", 999),
                training("企业实践", 999));
        List<Achievement> achievements = List.of(
                achievement("科研成果", "课题", "国家级课题"),
                achievement("科研成果", "课题", "国家级课题"),
                achievement("科研成果", "课题", "国家级课题")
        );
        Map<String, Double> scores = calculator.compute(teacher("博士研究生", "教授"), trainings, achievements,
                List.of(task("已完成")));

        for (Double v : scores.values()) {
            assertTrue(v >= 0 && v <= 100, "分数应在 0~100 之间：" + v);
        }
    }

    @Test
    @DisplayName("评分口径可通过配置调整")
    void scorePropertiesAreConfigurable() {
        ScoreProperties custom = new ScoreProperties();
        custom.setGrowthBase(10);
        custom.setTeachingBase(20);
        ScoreCalculator customCalculator = new ScoreCalculator(custom);

        Map<String, Double> scores = customCalculator.compute(teacher(null, null), List.of(), List.of(), List.of());
        assertEquals(20.0, scores.get(ScoreCalculator.DIM_TEACHING));
        assertEquals(10.0, scores.get(ScoreCalculator.DIM_GROWTH));
    }

    @Test
    @DisplayName("教师为空时返回空结果而不是抛异常")
    void nullTeacherReturnsEmpty() {
        assertTrue(calculator.compute(null, List.of(), List.of(), List.of()).isEmpty());
    }

    // ---------- 构造测试数据 ----------

    private Teacher teacher(String education, String title) {
        Teacher t = new Teacher();
        t.setEmpNo("T001");
        t.setName("测试教师");
        t.setEducation(education);
        t.setTitle(title);
        return t;
    }

    private Training training(String category, double hours) {
        Training t = new Training();
        t.setCategory(category);
        t.setHours(BigDecimal.valueOf(hours));
        t.setStatus("已完成");
        return t;
    }

    private Achievement achievement(String category, String type, String subType) {
        Achievement a = new Achievement();
        a.setCategory(category);
        a.setType(type);
        a.setSubType(subType);
        a.setStatus("已审核");
        return a;
    }

    private PlanTask task(String status) {
        PlanTask t = new PlanTask();
        t.setStatus(status);
        return t;
    }
}
