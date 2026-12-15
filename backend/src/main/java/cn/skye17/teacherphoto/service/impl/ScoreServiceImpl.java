// @author skye17
// 评分业务层实现：按工号（+可选周期）查询 t_score
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.entity.Score;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.mapper.ScoreMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.service.ScoreRuleService;
import cn.skye17.teacherphoto.service.ScoreService;
import cn.skye17.teacherphoto.support.AccessGuard;
import cn.skye17.teacherphoto.support.EthicsScoreSupport;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ScoreServiceImpl implements ScoreService {

    private final ScoreMapper scoreMapper;
    private final TeacherMapper teacherMapper;
    private final EthicsScoreSupport ethicsScoreSupport;
    private final ScoreRuleService scoreRuleService;
    private final AccessGuard accessGuard;

    /** 允许手工评分的四维（师德师风由一票否决统一给出，禁止手工覆盖） */
    private static final Set<String> MANUAL_DIMS = Set.of("教学实绩", "科研产出", "教研发展", "专业成长");

    /**
     * 按工号查询评分
     * 缓存键形如 score::emp:T001:2025-2026-2；period 为空时用 all 占位，
     * 这样"查全部周期"和"查某一学期"不会互相覆盖缓存
     */
    @Override
    @Cacheable(cacheNames = "score",
            key = "'emp:' + #empNo + ':' + (#period != null && !#period.isEmpty() ? #period : 'all')")
    public List<Score> listByEmpNo(String empNo, String period) {
        if (empNo == null || empNo.trim().isEmpty()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        LambdaQueryWrapper<Score> query = new LambdaQueryWrapper<>();
        query.eq(Score::getEmpNo, empNo.trim());
        // 周期可选：传了才过滤，让前端可以固定看某一学期
        if (period != null && !period.trim().isEmpty()) {
            query.eq(Score::getPeriod, period.trim());
        }
        query.orderByAsc(Score::getId);
        List<Score> list = scoreMapper.selectList(query);
        // 不传周期时：演示数据已按多期存放，这里默认只返回该教师"最新一期"的得分，
        // 避免画像页 / AI 点评混入历史学期的旧分（成长分析会单独走 GrowthService 取全周期）
        if (period == null || period.trim().isEmpty()) {
            String latest = list.stream().map(Score::getPeriod).max(String::compareTo).orElse(null);
            if (latest != null) {
                list = list.stream().filter(s -> latest.equals(s.getPeriod()))
                        .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
            }
        }
        // 四维动态评分：按业务数据（培训学时 / 教科研成果 / 计划任务 / 学历职称）实时计算并覆盖，
        // 保证画像、看板、预警看到的都是"算出来的分"，而不是库里的静态值。
        // 仅在查询"最新一期"时覆盖；显式查历史学期时保留库中历史值
        if (period == null || period.trim().isEmpty()) {
            Teacher teacher = teacherMapper.selectOne(
                    new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, empNo.trim()));
            if (teacher != null) {
                Map<String, Double> ruleScores = scoreRuleService.compute(teacher);
                for (Score s : list) {
                    // 手工录入的维度不再被规则分覆盖，保证管理端调整能真正生效
                    if (Objects.equals(1, s.getManual())) continue;
                    Double v = ruleScores.get(s.getDimName());
                    if (v != null) s.setScore(BigDecimal.valueOf(v));
                }
            }
        }
        // 师德师风一票否决：统一覆盖为 100 分（无问题）/ 0 分（有问题）
        ethicsScoreSupport.applyToScores(list, empNo.trim());
        return list;
    }

    @Override
    @CacheEvict(cacheNames = {"score", "deptStats"}, allEntries = true)
    public Score saveManual(String empNo, String dimName, BigDecimal score, String period) {
        String no = requireEmpNo(empNo);
        String dim = requireDim(dimName);
        BigDecimal value = requireScore(score);
        String p = requirePeriod(period);
        accessGuard.assertCanManageTeacher(no);
        accessGuard.requireTeacher(no);

        // 同一教师 + 维度 + 周期唯一：已存在则直接覆盖并标记为手工分
        Score old = scoreMapper.selectOne(new LambdaQueryWrapper<Score>()
                .eq(Score::getEmpNo, no)
                .eq(Score::getDimName, dim)
                .eq(Score::getPeriod, p));
        if (old != null) {
            old.setScore(value);
            old.setManual(1);
            scoreMapper.updateById(old);
            return old;
        }
        Score entity = new Score();
        entity.setEmpNo(no);
        entity.setDimName(dim);
        entity.setScore(value);
        entity.setPeriod(p);
        entity.setManual(1);
        scoreMapper.insert(entity);
        return entity;
    }

    @Override
    @CacheEvict(cacheNames = {"score", "deptStats"}, allEntries = true)
    public void updateManual(Long id, BigDecimal score) {
        BigDecimal value = requireScore(score);
        Score old = requireManual(id);
        // 权限：手工分同样受数据范围约束，避免教师直接调接口篡改他人评分
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        old.setScore(value);
        scoreMapper.updateById(old);
    }

    @Override
    @CacheEvict(cacheNames = {"score", "deptStats"}, allEntries = true)
    public void deleteManual(Long id) {
        Score old = requireManual(id);
        // 权限：删除（回到规则分）同样按数据范围校验
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        // 不是物理删除：把标记恢复为规则计算，并立即用当前业务数据重算该维度，
        // 这样即使后续查询指定了历史周期，看到的也是"回到规则"的分数而不是残留手工分
        Teacher teacher = teacherMapper.selectOne(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, old.getEmpNo()));
        if (teacher != null) {
            Double v = scoreRuleService.compute(teacher).get(old.getDimName());
            if (v != null) {
                old.setScore(BigDecimal.valueOf(v));
            }
        }
        old.setManual(0);
        scoreMapper.updateById(old);
    }

    /** 取手工评分记录：不存在或不是手工分都拒绝 */
    private Score requireManual(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("缺少评分记录编号");
        }
        Score old = scoreMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("评分记录不存在，可能已被删除");
        }
        if (!Objects.equals(1, old.getManual())) {
            throw new IllegalArgumentException("规则计算的评分不可在此删除，请直接修改业务数据");
        }
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        return old;
    }

    private String requireEmpNo(String empNo) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        return empNo.trim();
    }

    private String requireDim(String dimName) {
        if (dimName == null || !MANUAL_DIMS.contains(dimName)) {
            throw new IllegalArgumentException("仅可手工录入：教学实绩/科研产出/教研发展/专业成长（师德师风由一票否决规则生成）");
        }
        return dimName;
    }

    private BigDecimal requireScore(BigDecimal score) {
        if (score == null || score.compareTo(BigDecimal.ZERO) < 0
                || score.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("评分必须在 0~100 之间");
        }
        return score;
    }

    private String requirePeriod(String period) {
        if (period == null || period.isBlank()) {
            throw new IllegalArgumentException("请指定评价周期（如 2025-2026-2）");
        }
        return period.trim();
    }
}
