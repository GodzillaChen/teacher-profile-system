// @author skye17
// 成长分析业务层实现：基于 t_score 多期评分 + t_teacher 入职时间做聚合
// 计算口径（与 DeptStatsServiceImpl 保持一致）：
//   综合分 = 该教师某周期内各维度得分的平均分
// 教师端：本人综合分逐期曲线 vs 全校平均 vs 同入职年份平均，另附各维度环比变化
// 管理端：按入职年份分组，比较各年份教师最新一期的综合/各维度平均分
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.dto.EmpGrowthDTO;
import cn.skye17.teacherphoto.dto.EmployYearGrowthDTO;
import cn.skye17.teacherphoto.entity.Dimension;
import cn.skye17.teacherphoto.entity.Score;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.mapper.DimensionMapper;
import cn.skye17.teacherphoto.mapper.ScoreMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.service.GrowthService;
import cn.skye17.teacherphoto.support.EthicsScoreSupport;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GrowthServiceImpl implements GrowthService {

    private final TeacherMapper teacherMapper;
    private final ScoreMapper scoreMapper;
    private final DimensionMapper dimensionMapper;
    private final EthicsScoreSupport ethicsScoreSupport;
    private final cn.skye17.teacherphoto.service.ScoreRuleService scoreRuleService;

    @Override
    public EmpGrowthDTO empGrowth(String empNo) {
        if (empNo == null || empNo.trim().isEmpty()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        // 一次加载全校教师 + 全校评分，内存聚合（数据量小）
        List<Teacher> teachers = teacherMapper.selectList(null);
        Map<String, Teacher> teacherByEmp = teachers.stream()
                .collect(Collectors.toMap(Teacher::getEmpNo, t -> t, (a, b) -> a));
        Map<String, Map<String, Map<String, Double>>> scoreByEmp = groupScores(teachers);

        Teacher me = teacherByEmp.get(empNo.trim());
        EmpGrowthDTO dto = new EmpGrowthDTO();
        if (me != null) {
            dto.setEmpNo(me.getEmpNo());
            dto.setName(me.getName());
        }

        Map<String, Map<String, Double>> myPeriods = scoreByEmp.get(empNo.trim());
        if (myPeriods == null || myPeriods.isEmpty()) {
            return dto; // 无评分数据，返回空结构由前端展示"暂无"
        }

        // 周期升序
        List<String> periods = myPeriods.keySet().stream().sorted().toList();
        dto.setPeriods(periods);

        int myYear = me != null && me.getEmployDate() != null ? me.getEmployDate().getYear() : -1;
        for (String p : periods) {
            dto.getMyTotal().add(round1(totalOf(myPeriods.get(p))));
            dto.getSchoolAvg().add(round1(avgTotalForPeriod(p, t -> true, teachers, scoreByEmp)));
            dto.getSameYearAvg().add(round1(avgTotalForPeriod(p,
                    t -> t.getEmployDate() != null && t.getEmployDate().getYear() == myYear,
                    teachers, scoreByEmp)));
        }

        // 各维度环比：最新一期 vs 上一期
        String latest = periods.get(periods.size() - 1);
        String prev = periods.size() >= 2 ? periods.get(periods.size() - 2) : null;
        Map<String, Double> latestMap = myPeriods.get(latest);
        Map<String, Double> prevMap = prev != null ? myPeriods.get(prev) : null;
        for (String dim : dims()) {
            EmpGrowthDTO.DimGrowth dg = new EmpGrowthDTO.DimGrowth();
            dg.setDim(dim);
            dg.setLatest(latestMap != null && latestMap.get(dim) != null ? round1(latestMap.get(dim)) : null);
            dg.setPrev(prevMap != null && prevMap.get(dim) != null ? round1(prevMap.get(dim)) : null);
            if (dg.getLatest() != null && dg.getPrev() != null) {
                dg.setChange(round1(dg.getLatest() - dg.getPrev()));
            }
            dto.getDims().add(dg);
        }
        return dto;
    }

    @Override
    public EmployYearGrowthDTO employYearGrowth() {
        List<Teacher> teachers = teacherMapper.selectList(null);
        Map<String, Map<String, Map<String, Double>>> scoreByEmp = groupScores(teachers);

        // 最新一期（全校统一）
        List<Score> allScores = scoreMapper.selectList(null);
        String latestPeriod = allScores.stream().map(Score::getPeriod).max(String::compareTo).orElse(null);

        EmployYearGrowthDTO dto = new EmployYearGrowthDTO();
        if (latestPeriod == null) {
            return dto;
        }

        // 入职年份升序（忽略缺失入职时间的教师）
        List<Integer> years = teachers.stream()
                .filter(t -> t.getEmployDate() != null)
                .map(t -> t.getEmployDate().getYear())
                .distinct().sorted().toList();

        for (int y : years) {
            dto.getYears().add(y);
            long cnt = teachers.stream()
                    .filter(t -> t.getEmployDate() != null && t.getEmployDate().getYear() == y)
                    .count();
            dto.getCounts().add((int) cnt);
            Predicate<Teacher> sameYear = t -> t.getEmployDate() != null && t.getEmployDate().getYear() == y;
            dto.getAvgTotal().add(round1(avgTotalForPeriod(latestPeriod, sameYear, teachers, scoreByEmp)));
        }

        // 各维度按入职年份的平均分
        for (String dim : dims()) {
            EmployYearGrowthDTO.DimYear dy = new EmployYearGrowthDTO.DimYear();
            dy.setDim(dim);
            for (int y : years) {
                dy.getValues().add(round1(avgDimForYearPeriod(y, latestPeriod, dim, teachers, scoreByEmp)));
            }
            dto.getDims().add(dy);
        }
        return dto;
    }

    // ---------- 公共聚合工具 ----------

    /** 维度顺序（与画像/看板一致） */
    private List<String> dims() {
        return dimensionMapper.selectList(
                        new LambdaQueryWrapper<Dimension>().orderByAsc(Dimension::getSort))
                .stream().map(Dimension::getName).toList();
    }

    /** 全校评分按 empNo -> period -> dim -> score 分组（最新一期四维按业务数据动态计算，师德统一覆盖） */
    private Map<String, Map<String, Map<String, Double>>> groupScores(List<Teacher> teachers) {
        Map<String, Map<String, Map<String, Double>>> byEmp = new HashMap<>();
        // 手工评分：emp -> period -> 维度集合，规则分不得覆盖这些维度
        Map<String, Map<String, java.util.Set<String>>> manualDims = new HashMap<>();
        for (Score s : scoreMapper.selectList(null)) {
            byEmp.computeIfAbsent(s.getEmpNo(), k -> new HashMap<>())
                    .computeIfAbsent(s.getPeriod(), k -> new HashMap<>())
                    .put(s.getDimName(), s.getScore().doubleValue());
            if (java.util.Objects.equals(1, s.getManual())) {
                manualDims.computeIfAbsent(s.getEmpNo(), k -> new HashMap<>())
                        .computeIfAbsent(s.getPeriod(), k -> new java.util.HashSet<>())
                        .add(s.getDimName());
            }
        }
        // 四维动态评分：按学期末回溯累计业务数据计算（历史学期同样按规则算，保证成长曲线口径一致）
        java.util.Set<String> periods = byEmp.values().stream()
                .flatMap(m -> m.keySet().stream())
                .collect(java.util.stream.Collectors.toSet());
        Map<String, Map<String, Map<String, Double>>> ruleByPeriod = new HashMap<>();
        for (String p : periods) {
            ruleByPeriod.put(p, scoreRuleService.computeAllUpTo(teachers, periodEnd(p)));
        }
        for (Map.Entry<String, Map<String, Map<String, Double>>> e : byEmp.entrySet()) {
            for (Map.Entry<String, Map<String, Double>> pe : e.getValue().entrySet()) {
                Map<String, Map<String, Double>> byEmpPeriod = ruleByPeriod.get(pe.getKey());
                Map<String, Double> rs = byEmpPeriod == null ? null : byEmpPeriod.get(e.getKey());
                if (rs != null) {
                    java.util.Set<String> skip = manualDims
                            .getOrDefault(e.getKey(), java.util.Map.of())
                            .getOrDefault(pe.getKey(), java.util.Set.of());
                    for (Map.Entry<String, Double> re : rs.entrySet()) {
                        if (!skip.contains(re.getKey())) {
                            pe.getValue().put(re.getKey(), re.getValue());
                        }
                    }
                }
            }
        }
        ethicsScoreSupport.applyPeriods(byEmp, teachers);
        return byEmp;
    }

    /** 学期末日期：如 2024-2025-1 -> 2025-01-31，2024-2025-2 -> 2025-07-31 */
    private java.time.LocalDate periodEnd(String period) {
        try {
            String[] p = period.split("-");
            int startYear = Integer.parseInt(p[0]);
            int term = Integer.parseInt(p[2]);
            return term == 1
                    ? java.time.LocalDate.of(startYear + 1, 1, 31)
                    : java.time.LocalDate.of(startYear + 1, 7, 31);
        } catch (Exception e) {
            return null; // 无法识别的周期按"不限日期"处理
        }
    }

    /** 某周期内五维平均分；dimMap 为空返回 null */
    private Double totalOf(Map<String, Double> dimMap) {
        if (dimMap == null || dimMap.isEmpty()) return null;
        return dimMap.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    /** 满足 filter 的教师在某周期的综合平均分（只统计该周期有分的教师） */
    private Double avgTotalForPeriod(String period, Predicate<Teacher> filter,
                                     List<Teacher> teachers,
                                     Map<String, Map<String, Map<String, Double>>> scoreByEmp) {
        Map<String, Teacher> teacherByEmp = teachers.stream()
                .collect(Collectors.toMap(Teacher::getEmpNo, t -> t, (a, b) -> a));
        double sum = 0;
        int cnt = 0;
        for (Map.Entry<String, Map<String, Map<String, Double>>> e : scoreByEmp.entrySet()) {
            Teacher t = teacherByEmp.get(e.getKey());
            if (t == null || !filter.test(t)) continue;
            Double total = totalOf(e.getValue().get(period));
            if (total != null) {
                sum += total;
                cnt++;
            }
        }
        return cnt == 0 ? null : sum / cnt;
    }

    /** 某入职年份教师在指定周期某维度的平均分 */
    private Double avgDimForYearPeriod(int year, String period, String dim,
                                       List<Teacher> teachers,
                                       Map<String, Map<String, Map<String, Double>>> scoreByEmp) {
        Map<String, Teacher> teacherByEmp = teachers.stream()
                .collect(Collectors.toMap(Teacher::getEmpNo, t -> t, (a, b) -> a));
        double sum = 0;
        int cnt = 0;
        for (Map.Entry<String, Map<String, Map<String, Double>>> e : scoreByEmp.entrySet()) {
            Teacher t = teacherByEmp.get(e.getKey());
            if (t == null || t.getEmployDate() == null || t.getEmployDate().getYear() != year) continue;
            Map<String, Double> dimMap = e.getValue().get(period);
            if (dimMap != null && dimMap.get(dim) != null) {
                sum += dimMap.get(dim);
                cnt++;
            }
        }
        return cnt == 0 ? null : sum / cnt;
    }

    /** 保留一位小数 */
    private Double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
