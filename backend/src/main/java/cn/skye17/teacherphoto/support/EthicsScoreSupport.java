// @author skye17
// 师德师风一票否决计分规则（全系统唯一口径）：
//   师德师风维度满分 100 分，默认所有教师记 100 分；
//   一旦该教师被标记存在师德师风问题（t_teacher.ethics_issue = 1），该维度一律记 0 分。
// 所有读取评分的业务（画像五维、部门看板、预警、对比报表、成长分析）都必须经过本类覆盖，
// 避免各页面口径不一致。
package cn.skye17.teacherphoto.support;

import cn.skye17.teacherphoto.entity.Score;
import cn.skye17.teacherphoto.entity.Teacher;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class EthicsScoreSupport {

    /** 师德师风维度名称（与 t_dimension.name 保持一致） */
    public static final String DIM = "师德师风";

    /** 无问题时的师德师风得分 */
    public static final double FULL_SCORE = 100.0;

    /** 存在问题时的师德师风得分（一票否决） */
    public static final double VETO_SCORE = 0.0;

    private final TeacherMapper teacherMapper;

    /** 是否发生师德师风问题 */
    public boolean hasIssue(Teacher teacher) {
        return teacher != null && teacher.getEthicsIssue() != null && teacher.getEthicsIssue() == 1;
    }

    /** 该教师当前的师德师风得分：无问题 100 / 有问题 0 */
    public double scoreOf(Teacher teacher) {
        return hasIssue(teacher) ? VETO_SCORE : FULL_SCORE;
    }

    /**
     * 覆盖「最新一期」评分结构：empNo -> (维度 -> 分数)
     * 有评分记录的教师在师德师风维度统一改写为 100 / 0；原本缺该维度的也补上，保证"人人有分"
     */
    public void apply(Map<String, Map<String, Double>> scoreMap, Collection<Teacher> teachers) {
        Map<String, Double> ethicsByEmp = ethicsMap(teachers);
        for (Map.Entry<String, Map<String, Double>> e : scoreMap.entrySet()) {
            Map<String, Double> dimMap = e.getValue();
            if (dimMap == null || dimMap.isEmpty()) continue; // 完全无评分记录的不凭空造分
            dimMap.put(DIM, ethicsByEmp.getOrDefault(e.getKey(), FULL_SCORE));
        }
    }

    /**
     * 覆盖「多期」评分结构：empNo -> (period -> (维度 -> 分数))
     * 成长分析逐期对比时同样适用，保证历史曲线也遵循一票否决规则
     */
    public void applyPeriods(Map<String, Map<String, Map<String, Double>>> scoreByEmp,
                             Collection<Teacher> teachers) {
        Map<String, Double> ethicsByEmp = ethicsMap(teachers);
        for (Map.Entry<String, Map<String, Map<String, Double>>> e : scoreByEmp.entrySet()) {
            double ethics = ethicsByEmp.getOrDefault(e.getKey(), FULL_SCORE);
            for (Map<String, Double> dimMap : e.getValue().values()) {
                if (dimMap == null || dimMap.isEmpty()) continue;
                dimMap.put(DIM, ethics);
            }
        }
    }

    /**
     * 覆盖单次查询返回的评分列表（画像页五维 / AI 点评取数）
     * 列表为空时直接返回；缺师德师风记录则补一条，避免页面显示"待评价"
     */
    public void applyToScores(List<Score> list, String empNo) {
        if (list == null || list.isEmpty()) return;
        Teacher teacher = teacherMapper.selectOne(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, empNo));
        double ethics = scoreOf(teacher);
        String period = list.get(0).getPeriod();

        boolean found = false;
        for (Score s : list) {
            if (DIM.equals(s.getDimName())) {
                s.setScore(BigDecimal.valueOf(ethics));
                found = true;
            }
        }
        if (!found) {
            Score s = new Score();
            s.setEmpNo(empNo);
            s.setDimName(DIM);
            s.setScore(BigDecimal.valueOf(ethics));
            s.setPeriod(period);
            list.add(s);
        }
    }

    /** 批量取 empNo -> 师德师风得分（100 / 0） */
    private Map<String, Double> ethicsMap(Collection<Teacher> teachers) {
        Map<String, Double> map = new HashMap<>();
        for (Teacher t : teachers) {
            map.put(t.getEmpNo(), scoreOf(t));
        }
        return map;
    }
}
