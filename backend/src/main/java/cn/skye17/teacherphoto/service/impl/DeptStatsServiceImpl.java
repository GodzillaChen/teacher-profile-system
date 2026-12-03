// @author skye17
// 业务层实现：部门统计聚合
// 计算口径（教学演示约定，集中写在这里方便统一修改）：
//   综合分   = 该教师五个维度的平均分
//   等级     = 优秀（>=85）/ 良好（>=70）/ 待提升（<70）
//   预警     = 重度：任一维度 <60；中度：任一维度 60~70；轻度：综合分 70~75
//             每人只归最高一级，reason 记录触发预警的维度与分数
// 实现方式：教师 + 评分两张表各查一次（数据量小，116 教师 / 580 评分），
//           全部聚合在内存完成，代码直白、教学可读；量级再大时再改 SQL GROUP BY
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.dto.DeptStatsDTO;
import cn.skye17.teacherphoto.config.ScoreProperties;
import cn.skye17.teacherphoto.entity.Dimension;
import cn.skye17.teacherphoto.entity.Score;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.mapper.DimensionMapper;
import cn.skye17.teacherphoto.mapper.ScoreMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.service.DeptStatsService;
import cn.skye17.teacherphoto.service.ScoreRuleService;
import cn.skye17.teacherphoto.support.EthicsScoreSupport;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DeptStatsServiceImpl implements DeptStatsService {

    private final TeacherMapper teacherMapper;
    private final ScoreMapper scoreMapper;
    private final DimensionMapper dimensionMapper;
    private final EthicsScoreSupport ethicsScoreSupport;
    private final ScoreRuleService scoreRuleService;
    private final ScoreProperties scoreProperties;

    @Override
    @Cacheable(cacheNames = "deptStats", key = "#dept == null || #dept == '' ? 'all' : #dept")
    public DeptStatsDTO stats(String dept) {
        // dept 为空 = 全校范围（校级历史档案页使用），否则按部门过滤（部门端页面使用）
        boolean all = Objects.isNull(dept) || dept.isBlank();

        // 1. 全校教师档案（一次查全，内存里按部门过滤）
        List<Teacher> allTeachers = teacherMapper.selectList(null);
        List<Teacher> deptTeachers = all
                ? allTeachers
                : allTeachers.stream().filter(t -> dept.equals(t.getDept())).toList();

        // 2. 全校评分：empNo -> (维度 -> 分数)；评分已按多期存放，这里只取"最新一期"，
        //    保证部门看板 / 预警 / 报表统计的是当前学期口径（成长趋势由 GrowthService 单独处理）
        List<Score> allScores = scoreMapper.selectList(null);
        String latestPeriod = allScores.stream().map(Score::getPeriod).max(String::compareTo).orElse(null);
        if (latestPeriod != null) {
            allScores = allScores.stream().filter(s -> latestPeriod.equals(s.getPeriod())).toList();
        }
        Map<String, Map<String, Double>> scoreMap = new HashMap<>();
        // 手工评分维度：规则分不得覆盖（手工分是管理端有意调整的结果）
        Map<String, Set<String>> manualDims = new HashMap<>();
        for (Score s : allScores) {
            scoreMap.computeIfAbsent(s.getEmpNo(), k -> new HashMap<>())
                    .put(s.getDimName(), s.getScore().doubleValue());
            if (Objects.equals(1, s.getManual())) {
                manualDims.computeIfAbsent(s.getEmpNo(), k -> new HashSet<>()).add(s.getDimName());
            }
        }
        // 四维动态评分：按培训学时 / 教科研成果 / 计划任务 / 学历职称实时计算，覆盖库中静态值
        Map<String, Map<String, Double>> ruleScores = scoreRuleService.computeAll(allTeachers);
        for (Map.Entry<String, Map<String, Double>> e : scoreMap.entrySet()) {
            Map<String, Double> dimMap = e.getValue();
            Map<String, Double> rs = ruleScores.get(e.getKey());
            if (dimMap == null || rs == null) continue;
            Set<String> skip = manualDims.getOrDefault(e.getKey(), Set.of());
            for (Map.Entry<String, Double> re : rs.entrySet()) {
                if (!skip.contains(re.getKey())) {
                    dimMap.put(re.getKey(), re.getValue());
                }
            }
        }
        // 师德师风一票否决：无问题记 100 分、有问题记 0 分（覆盖 t_score 原始值）
        ethicsScoreSupport.apply(scoreMap, allTeachers);

        // 3. 维度顺序（雷达图/柱状图的展示顺序）
        List<String> dims = dimensionMapper.selectList(
                        new LambdaQueryWrapper<Dimension>().orderByAsc(Dimension::getSort))
                .stream().map(Dimension::getName).toList();

        // 4. 每人综合分（五维平均）
        Map<String, Double> totalMap = new HashMap<>();
        for (Map.Entry<String, Map<String, Double>> e : scoreMap.entrySet()) {
            totalMap.put(e.getKey(), e.getValue().values().stream()
                    .mapToDouble(Double::doubleValue).average().orElse(0));
        }

        // 5. 维度平均分：本部门 / 全校
        List<DeptStatsDTO.DimScore> avgScores = new ArrayList<>();
        for (String dim : dims) {
            DeptStatsDTO.DimScore ds = new DeptStatsDTO.DimScore();
            ds.setDim(dim);
            ds.setDeptAvg(avgOf(deptTeachers, dim, scoreMap));
            ds.setSchoolAvg(avgOf(allTeachers, dim, scoreMap));
            avgScores.add(ds);
        }

        // 6. 等级与预警（每人只归最高一级）
        long passCount = 0;
        long excellentCount = 0;
        int heavy = 0, medium = 0, light = 0;
        List<DeptStatsDTO.WarnTeacher> warnTeachers = new ArrayList<>();
        for (Teacher t : deptTeachers) {
            Map<String, Double> dimScore = scoreMap.get(t.getEmpNo());
            Double total = totalMap.get(t.getEmpNo());
            if (total == null) continue; // 无评分数据不参与等级/预警统计
            if (total >= scoreProperties.getPassThreshold()) passCount++;
            if (total >= scoreProperties.getExcellentThreshold()) excellentCount++;
            // 收集触发预警的原因（维度 + 分数）
            List<String> reasons = new ArrayList<>();
            if (dimScore != null) {
                for (String dim : dims) {
                    Double v = dimScore.get(dim);
                    if (v != null && v < scoreProperties.getPassThreshold()) {
                        reasons.add(dim + " " + v + "分");
                    }
                }
            }
            boolean hasBelow60 = dimScore != null
                    && dimScore.values().stream().anyMatch(v -> v < scoreProperties.getWarningThreshold());
            boolean hasBelow70 = !reasons.isEmpty();
            String level = null;
            if (hasBelow60) {
                level = "heavy";
                heavy++;
            } else if (hasBelow70) {
                level = "medium";
                medium++;
            } else if (total >= scoreProperties.getPassThreshold()
                    && total < scoreProperties.getLightWarningThreshold()) {
                level = "light";
                light++;
                reasons.add("综合分 " + round1(total) + " 分（偏低）");
            }
            if (level != null) {
                DeptStatsDTO.WarnTeacher w = new DeptStatsDTO.WarnTeacher();
                w.setEmpNo(t.getEmpNo());
                w.setName(t.getName());
                w.setTitle(t.getTitle());
                w.setLevel(level);
                w.setReasons(reasons);
                w.setTotal(round1(total));
                warnTeachers.add(w);
            }
        }
        // 预警清单排序：重度在前，同级按综合分升序（最需要关注的排前面）
        Map<String, Integer> levelOrder = Map.of("heavy", 0, "medium", 1, "light", 2);
        warnTeachers.sort(Comparator
                .comparingInt((DeptStatsDTO.WarnTeacher w) -> levelOrder.getOrDefault(w.getLevel(), 9))
                .thenComparing(DeptStatsDTO.WarnTeacher::getTotal));

        // 7. 教师明细（报表导出页）：按工号升序
        List<DeptStatsDTO.TeacherRow> rows = new ArrayList<>();
        deptTeachers.stream()
                .sorted(Comparator.comparing(Teacher::getEmpNo))
                .forEach(t -> {
                    DeptStatsDTO.TeacherRow r = new DeptStatsDTO.TeacherRow();
                    r.setEmpNo(t.getEmpNo());
                    r.setName(t.getName());
                    r.setDept(t.getDept());
                    r.setTitle(t.getTitle());
                    r.setTeachYears(t.getTeachYears());
                    r.setEducation(t.getEducation());
                    Double total = totalMap.get(t.getEmpNo());
                    if (total != null) {
                        r.setTotal(round1(total));
                        r.setLevel(total >= scoreProperties.getExcellentThreshold() ? "优秀"
                                : total >= scoreProperties.getPassThreshold() ? "良好" : "待提升");
                    }
                    rows.add(r);
                });

        // 8. 组装返回
        DeptStatsDTO dto = new DeptStatsDTO();
        dto.setDept(all ? "全部部门" : dept);
        dto.setTeacherCount(deptTeachers.size());
        dto.setSchoolTeacherCount(allTeachers.size());
        dto.setPassCount(passCount);
        dto.setExcellentCount(excellentCount);
        dto.setHeavy(heavy);
        dto.setMedium(medium);
        dto.setLight(light);
        dto.setAvgScores(avgScores);
        dto.setWarnTeachers(warnTeachers);
        dto.setTeachers(rows);
        return dto;
    }

    @Override
    @Cacheable(cacheNames = "deptStats", key = "'rank:' + #empNo")
    public Map<String, Object> rank(String empNo) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        String no = empNo.trim();
        // 复用全校统计（含缓存），只把"本人排名"返回给教师端，不下发全校明细
        DeptStatsDTO dto = stats(null);
        List<DeptStatsDTO.TeacherRow> rows = new ArrayList<>(dto.getTeachers());
        rows.sort(Comparator
                .comparingDouble((DeptStatsDTO.TeacherRow r) -> r.getTotal() == null ? 0 : r.getTotal())
                .reversed());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("empNo", no);
        int idx = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (no.equals(rows.get(i).getEmpNo())) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            result.put("school", null);
            result.put("dept", null);
            return result;
        }
        String dept = rows.get(idx).getDept();
        List<DeptStatsDTO.TeacherRow> sameDept = dept == null ? List.of()
                : rows.stream().filter(r -> dept.equals(r.getDept())).toList();
        int deptIdx = -1;
        for (int i = 0; i < sameDept.size(); i++) {
            if (no.equals(sameDept.get(i).getEmpNo())) {
                deptIdx = i;
                break;
            }
        }
        Map<String, Object> school = new LinkedHashMap<>();
        school.put("rank", idx + 1);
        school.put("total", rows.size());
        Map<String, Object> deptRank = new LinkedHashMap<>();
        deptRank.put("rank", deptIdx + 1);
        deptRank.put("total", sameDept.size());
        deptRank.put("name", dept);
        result.put("school", school);
        result.put("dept", deptRank);
        return result;
    }

    /** 某维度平均分：只统计该维度有分的教师 */
    private Double avgOf(List<Teacher> teachers, String dim, Map<String, Map<String, Double>> scoreMap) {        double sum = 0;
        int cnt = 0;
        for (Teacher t : teachers) {
            Map<String, Double> m = scoreMap.get(t.getEmpNo());
            if (m != null && m.get(dim) != null) {
                sum += m.get(dim);
                cnt++;
            }
        }
        return cnt == 0 ? null : round1(sum / cnt);
    }

    /** 保留一位小数 */
    private Double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
