// @author skye17
// 四维评分规则实现：负责"取数 + 时间截断"，具体分值计算委托给 ScoreCalculator
// （纯计算器可单测；评分口径统一收敛到 application.yml 的 app.score）
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.entity.Achievement;
import cn.skye17.teacherphoto.entity.PlanTask;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.Training;
import cn.skye17.teacherphoto.mapper.AchievementMapper;
import cn.skye17.teacherphoto.mapper.PlanTaskMapper;
import cn.skye17.teacherphoto.mapper.TrainingMapper;
import cn.skye17.teacherphoto.service.ScoreRuleService;
import cn.skye17.teacherphoto.support.ScoreCalculator;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScoreRuleServiceImpl implements ScoreRuleService {

    private final TrainingMapper trainingMapper;
    private final AchievementMapper achievementMapper;
    private final PlanTaskMapper planTaskMapper;
    private final ScoreCalculator scoreCalculator;

    @Override
    public Map<String, Double> compute(Teacher teacher) {
        if (teacher == null || teacher.getEmpNo() == null) {
            return new HashMap<>();
        }
        List<Training> trainings = trainingMapper.selectList(
                new LambdaQueryWrapper<Training>().eq(Training::getEmpNo, teacher.getEmpNo()));
        List<Achievement> achievements = achievementMapper.selectList(
                new LambdaQueryWrapper<Achievement>().eq(Achievement::getEmpNo, teacher.getEmpNo()));
        List<PlanTask> tasks = planTaskMapper.selectList(
                new LambdaQueryWrapper<PlanTask>().eq(PlanTask::getEmpNo, teacher.getEmpNo()));
        return scoreCalculator.compute(teacher, trainings, achievements, tasks);
    }

    @Override
    public Map<String, Map<String, Double>> computeAll(List<Teacher> teachers) {
        return computeAllUpTo(teachers, null);
    }

    @Override
    public Map<String, Map<String, Double>> computeAllUpTo(List<Teacher> teachers, java.time.LocalDate endInclusive) {
        // 一次性加载三张业务表，按工号分组，避免逐人查询
        Map<String, List<Training>> trainingByEmp = trainingMapper.selectList(null).stream()
                .filter(x -> within(x.getTrainDate(), endInclusive))
                .collect(Collectors.groupingBy(Training::getEmpNo));
        Map<String, List<Achievement>> achievementByEmp = achievementMapper.selectList(null).stream()
                .filter(x -> within(parseAchieveDate(x.getAchieveDate()), endInclusive))
                .collect(Collectors.groupingBy(Achievement::getEmpNo));
        Map<String, List<PlanTask>> taskByEmp = planTaskMapper.selectList(null).stream()
                .filter(x -> within(x.getDeadline(), endInclusive))
                .collect(Collectors.groupingBy(PlanTask::getEmpNo));

        Map<String, Map<String, Double>> result = new HashMap<>();
        for (Teacher t : teachers) {
            result.put(t.getEmpNo(), scoreCalculator.compute(t,
                    trainingByEmp.getOrDefault(t.getEmpNo(), new ArrayList<>()),
                    achievementByEmp.getOrDefault(t.getEmpNo(), new ArrayList<>()),
                    taskByEmp.getOrDefault(t.getEmpNo(), new ArrayList<>())));
        }
        return result;
    }

    /** 日期是否在截止日之前（截止日为 null 表示不限；数据缺日期时按"计入"处理） */
    private boolean within(java.time.LocalDate date, java.time.LocalDate endInclusive) {
        if (endInclusive == null || date == null) return true;
        return !date.isAfter(endInclusive);
    }

    /** 成果的获得时间是 "2026-03" 这样的年月字符串，解析为当月最后一天 */
    private java.time.LocalDate parseAchieveDate(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return java.time.YearMonth.parse(s.trim()).atEndOfMonth();
        } catch (Exception e) {
            return null;
        }
    }
}
