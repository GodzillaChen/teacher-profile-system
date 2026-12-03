// @author skye17
// 培训画像业务层实现：一次查出该教师全部培训记录，再在内存里按年份/分类聚合
// 为什么用内存聚合而不是多条 SQL 的 GROUP BY？
//   单人培训记录通常只有几十条，一次查询比"每年一条统计 SQL"少几次数据库往返；
//   数据量长大后（如全校统计）再把聚合下移到 SQL，这里先用最直白的方式
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.dto.TrainingProfileDTO;
import cn.skye17.teacherphoto.entity.EduRecord;
import cn.skye17.teacherphoto.entity.HourTarget;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.Training;
import cn.skye17.teacherphoto.mapper.EduRecordMapper;
import cn.skye17.teacherphoto.mapper.HourTargetMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.mapper.TrainingMapper;
import cn.skye17.teacherphoto.service.TrainingService;
import cn.skye17.teacherphoto.support.AccessGuard;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrainingServiceImpl implements TrainingService {

    private final TrainingMapper trainingMapper;
    private final HourTargetMapper hourTargetMapper;
    private final TeacherMapper teacherMapper;
    private final EduRecordMapper eduRecordMapper;
    private final AccessGuard accessGuard;

    /** 学时分类（与画像页分类进度条一致） */
    private static final Set<String> VALID_CATEGORIES = Set.of("师德师风", "教学能力", "企业实践", "教研科研", "其他");
    /** 参与形式 */
    private static final Set<String> VALID_TRAIN_TYPES = Set.of("培训", "课程", "实践");
    /** 状态 */
    private static final Set<String> VALID_STATUS = Set.of("已完成", "进行中");

    /** 分类进度条固定展示顺序（与年度学时目标表里的四大类一致） */
    private static final List<String> CATEGORY_ORDER = List.of("师德师风", "教学能力", "企业实践", "教研科研");
    /** 继续教育：公共学时归类（师德师风 + 教学能力），其余计入专业学时 */
    private static final List<String> PUBLIC_CATEGORIES = List.of("师德师风", "教学能力");
    /** 继续教育年度总目标 90 学时 */
    private static final BigDecimal YEAR_TARGET = BigDecimal.valueOf(90);
    /** 专业教师：公共 30 + 专业 60 */
    private static final BigDecimal MAJOR_PUBLIC_TARGET = BigDecimal.valueOf(30);
    private static final BigDecimal MAJOR_MAJOR_TARGET = BigDecimal.valueOf(60);
    /** 半年一次检查（1 月 / 7 月），累计低于 60 学时预警 */
    private static final BigDecimal CHECK_THRESHOLD = BigDecimal.valueOf(60);
    /** 只有已完成的记录才计入"获得学时"与"完成项数" */
    private static final String STATUS_DONE = "已完成";
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    @Override
    @Cacheable(cacheNames = "training", key = "'emp:' + #empNo", sync = true)
    public TrainingProfileDTO getProfile(String empNo) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        String no = empNo.trim();

        // 1. 一次性取出该教师全部培训记录（按时间升序，便于生成年份序列）
        List<Training> records = trainingMapper.selectList(new LambdaQueryWrapper<Training>()
                .eq(Training::getEmpNo, no)
                .orderByAsc(Training::getTrainDate));

        // 2. 已完成记录：所有学时/学分/项数统计都基于它
        List<Training> done = records.stream().filter(this::isDone).toList();

        // 3. 年份序列：只取记录里真实出现过的年度（入职晚的教师自然少几年，不硬凑三年）
        List<Integer> years = records.stream()
                .map(r -> r.getTrainDate().getYear())
                .distinct()
                .sorted()
                .toList();

        TrainingProfileDTO dto = new TrainingProfileDTO();
        dto.setYears(years.stream().map(y -> y + "年").toList());
        dto.setHourSeries(new ArrayList<>());
        dto.setCreditSeries(new ArrayList<>());
        dto.setTrainSeries(new ArrayList<>());
        dto.setCourseSeries(new ArrayList<>());

        // 4. 逐年四项指标（对应「近3年对比分析」的分段切换）
        for (Integer year : years) {
            List<Training> ofYear = done.stream()
                    .filter(r -> r.getTrainDate().getYear() == year)
                    .toList();
            dto.getHourSeries().add(sum(ofYear, Training::getHours));
            dto.getCreditSeries().add(sum(ofYear, Training::getCredit));
            dto.getTrainSeries().add(countType(ofYear, "培训"));
            dto.getCourseSeries().add(countType(ofYear, "课程"));
        }

        // 5. 左侧「培训概览」
        TrainingProfileDTO.Summary summary = new TrainingProfileDTO.Summary();
        summary.setTotalHours(sum(done, Training::getHours));
        summary.setProjectCount(records.size());
        summary.setCompletionRate(percent(done.size(), records.size()));
        dto.setSummary(summary);

        // 6. 「学时汇总」：统计年度取记录里最新的年度（没有记录时用当前年份）
        int currentYear = years.isEmpty() ? LocalDate.now().getYear() : years.get(years.size() - 1);
        List<Training> doneThisYear = done.stream()
                .filter(r -> r.getTrainDate().getYear() == currentYear)
                .toList();
        List<HourTarget> targets = hourTargetMapper.selectList(new LambdaQueryWrapper<HourTarget>()
                .eq(HourTarget::getEmpNo, no)
                .eq(HourTarget::getYear, currentYear));

        BigDecimal targetHours = sum(targets, HourTarget::getTargetHours);
        BigDecimal doneHours = sum(doneThisYear, Training::getHours);

        TrainingProfileDTO.Hours hours = new TrainingProfileDTO.Hours();
        hours.setYear(currentYear);
        hours.setTargetHours(targetHours);
        hours.setDoneHours(doneHours);
        hours.setCompletionRate(percent(doneHours, targetHours));
        hours.setTotalHours(sum(done, Training::getHours));
        dto.setHours(hours);

        // 7. 各分类进度条：按固定顺序输出，没有目标的分类不展示
        dto.setHourProgress(new ArrayList<>());
        for (String category : sortedCategories(targets)) {
            BigDecimal target = sum(targets.stream()
                    .filter(t -> category.equals(t.getCategory())).toList(), HourTarget::getTargetHours);
            BigDecimal categoryDone = sum(doneThisYear.stream()
                    .filter(r -> category.equals(r.getCategory())).toList(), Training::getHours);
            TrainingProfileDTO.HourProgress progress = new TrainingProfileDTO.HourProgress();
            progress.setName(category);
            progress.setDone(categoryDone);
            progress.setTarget(target);
            dto.getHourProgress().add(progress);
        }

        // 8. 学时分类汇总（历年已完成学时，按分类求和后从大到小排）
        Map<String, BigDecimal> grouped = new LinkedHashMap<>();
        done.forEach(r -> grouped.merge(r.getCategory(), r.getHours(), BigDecimal::add));
        dto.setCategories(grouped.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(e -> {
                    TrainingProfileDTO.CategoryHour item = new TrainingProfileDTO.CategoryHour();
                    item.setName(e.getKey());
                    item.setValue(e.getValue());
                    return item;
                })
                .toList());

        // 9. 成长轨迹：最近 4 条记录（含进行中），按日期倒序
        dto.setTimeline(records.stream()
                .sorted(Comparator.comparing(Training::getTrainDate).reversed())
                .limit(4)
                .map(r -> {
                    TrainingProfileDTO.TimelineEvent event = new TrainingProfileDTO.TimelineEvent();
                    event.setDate(r.getTrainDate().format(MONTH_FORMAT));
                    event.setTitle(r.getTitle());
                    // 描述拼成"12 学时 · 学分 1.2 · 已完成"，去掉小数末尾多余的 0
                    event.setDesc(plain(r.getHours()) + " 学时 · 学分 " + plain(r.getCredit()) + " · " + r.getStatus());
                    event.setTag(r.getTrainType());
                    return event;
                })
                .toList());

        // 10. 继续教育学时（每年 90 学时，半年一查）
        //     检查点：7 月及以后看当年，1-6 月看上一年（1 月检查的是上一年度完成情况）
        LocalDate today = LocalDate.now();
        int checkMonth = today.getMonthValue() >= 7 ? 7 : 1;
        int eduYear = checkMonth == 7 ? today.getYear() : today.getYear() - 1;
        String checkPoint = eduYear + "年" + checkMonth + "月";

        List<Training> doneOfEduYear = done.stream()
                .filter(r -> r.getTrainDate().getYear() == eduYear)
                .toList();
        BigDecimal publicDone = sum(doneOfEduYear.stream()
                .filter(r -> PUBLIC_CATEGORIES.contains(r.getCategory())).toList(), Training::getHours);
        BigDecimal totalDone = sum(doneOfEduYear, Training::getHours);

        // 10.0 叠加教师手动上报、且已由二级权限审核通过的继续教育学时
        List<EduRecord> reported = eduRecordMapper.selectList(new LambdaQueryWrapper<EduRecord>()
                .eq(EduRecord::getEmpNo, no)
                .eq(EduRecord::getStatus, "已审核"));
        BigDecimal reportedPublic = reported.stream()
                .filter(r -> "公共".equals(r.getHourType()))
                .map(EduRecord::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reportedMajor = reported.stream()
                .filter(r -> "专业".equals(r.getHourType()))
                .map(EduRecord::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
        publicDone = publicDone.add(reportedPublic);
        totalDone = totalDone.add(reportedPublic).add(reportedMajor);

        BigDecimal majorDone = totalDone.subtract(publicDone);

        Teacher teacher = teacherMapper.selectOne(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, no));
        boolean isMajorTeacher = teacher != null && "专业教师".equals(teacher.getTeacherType());
        BigDecimal publicTarget = isMajorTeacher ? MAJOR_PUBLIC_TARGET : YEAR_TARGET;
        BigDecimal majorTarget = isMajorTeacher ? MAJOR_MAJOR_TARGET : BigDecimal.ZERO;
        boolean warning = totalDone.compareTo(CHECK_THRESHOLD) < 0;

        TrainingProfileDTO.Continuing cont = new TrainingProfileDTO.Continuing();
        cont.setYear(eduYear);
        cont.setTeacherType(isMajorTeacher ? "专业教师" : "公共教师");
        cont.setTotalTarget(YEAR_TARGET);
        cont.setTotalDone(totalDone);
        cont.setCompletionRate(percent(totalDone, YEAR_TARGET));
        cont.setPublicTarget(publicTarget);
        cont.setPublicDone(publicDone);
        cont.setMajorTarget(majorTarget);
        cont.setMajorDone(majorDone);
        cont.setCheckThreshold(CHECK_THRESHOLD);
        cont.setCheckPoint(checkPoint);
        cont.setWarning(warning);
        cont.setWarningText(warning
                ? "截至" + checkPoint + "，当年继续教育学时 " + plain(totalDone) + " 学时，低于 "
                  + plain(CHECK_THRESHOLD) + " 学时，请及时完成培训"
                : "截至" + checkPoint + "，当年继续教育学时 " + plain(totalDone) + " 学时，已达标");
        dto.setContinuing(cont);

        return dto;
    }

    @Override
    public List<Training> listByEmpNo(String empNo) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        accessGuard.assertCanViewTeacher(empNo.trim());
        return trainingMapper.selectList(new LambdaQueryWrapper<Training>()
                .eq(Training::getEmpNo, empNo.trim())
                .orderByDesc(Training::getTrainDate)
                .orderByDesc(Training::getId));
    }

    @Override
    @CacheEvict(cacheNames = {"training", "score", "deptStats"}, allEntries = true)
    public void add(Training training) {
        if (training == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        accessGuard.assertCanManageTeacher(training.getEmpNo());
        validate(training);
        training.setId(null);
        training.setEmpNo(training.getEmpNo().trim());
        trainingMapper.insert(training);
    }

    @Override
    @CacheEvict(cacheNames = {"training", "score", "deptStats"}, allEntries = true)
    public void update(Long id, Training training) {
        if (training == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        Training old = trainingMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("培训记录不存在，可能已被删除");
        }
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        validate(training);
        // 工号不可改：培训记录始终归属原教师，避免通过修改记录把数据"搬"给别人
        old.setTitle(training.getTitle().trim());
        old.setCategory(training.getCategory());
        old.setTrainType(training.getTrainType());
        old.setTrainDate(training.getTrainDate());
        old.setHours(training.getHours());
        old.setCredit(training.getCredit());
        old.setStatus(training.getStatus());
        trainingMapper.updateById(old);
    }

    @Override
    @CacheEvict(cacheNames = {"training", "score", "deptStats"}, allEntries = true)
    public void delete(Long id) {
        Training old = trainingMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("培训记录不存在，可能已被删除");
        }
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        trainingMapper.deleteById(id);
    }

    /** 必填与选项校验：工号必须是真实教师，分类/形式/状态取值合法 */
    private void validate(Training t) {
        if (t.getEmpNo() == null || t.getEmpNo().isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        accessGuard.requireTeacher(t.getEmpNo());
        if (t.getTitle() == null || t.getTitle().isBlank()) {
            throw new IllegalArgumentException("培训名称不能为空");
        }
        if (t.getCategory() == null || !VALID_CATEGORIES.contains(t.getCategory())) {
            throw new IllegalArgumentException("学时分类必须是：师德师风/教学能力/企业实践/教研科研/其他");
        }
        if (t.getTrainType() == null || !VALID_TRAIN_TYPES.contains(t.getTrainType())) {
            throw new IllegalArgumentException("参与形式必须是：培训/课程/实践");
        }
        if (t.getTrainDate() == null) {
            throw new IllegalArgumentException("请选择培训日期");
        }
        if (t.getHours() == null || t.getHours().compareTo(BigDecimal.ZERO) < 0
                || t.getHours().compareTo(BigDecimal.valueOf(999)) > 0) {
            throw new IllegalArgumentException("学时必须在 0~999 之间");
        }
        if (t.getCredit() == null || t.getCredit().compareTo(BigDecimal.ZERO) < 0
                || t.getCredit().compareTo(BigDecimal.valueOf(999)) > 0) {
            throw new IllegalArgumentException("学分必须在 0~999 之间");
        }
        if (t.getStatus() == null || !VALID_STATUS.contains(t.getStatus())) {
            throw new IllegalArgumentException("状态必须是：已完成/进行中");
        }
    }

    /** 是否已完成 */
    private boolean isDone(Training t) {
        return STATUS_DONE.equals(t.getStatus());
    }

    /** 按固定顺序排分类：先四大类，再把目标表里额外出现的分类追加在后面 */
    private List<String> sortedCategories(List<HourTarget> targets) {
        Map<String, Boolean> extra = targets.stream()
                .map(HourTarget::getCategory)
                .distinct()
                .filter(c -> !CATEGORY_ORDER.contains(c))
                .collect(Collectors.toMap(c -> c, c -> true, (a, b) -> a, LinkedHashMap::new));
        List<String> result = new ArrayList<>(CATEGORY_ORDER);
        result.addAll(extra.keySet());
        return result;
    }

    /** 求和（支持学时、学分、目标学时等任意 BigDecimal 字段） */
    private <T> BigDecimal sum(List<T> list, java.util.function.Function<T, BigDecimal> getter) {
        return list.stream()
                .map(getter)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 统计某种参与形式（培训/课程/实践）的条数 */
    private int countType(List<Training> list, String type) {
        return (int) list.stream().filter(r -> type.equals(r.getTrainType())).count();
    }

    /** 百分比：分母为 0 时返回 0，避免除零异常；四舍五入到整数 */
    private int percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.compareTo(BigDecimal.ZERO) == 0) {
            return 0;
        }
        return part.multiply(BigDecimal.valueOf(100))
                .divide(whole, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    /** 条数百分比 */
    private int percent(int part, int whole) {
        return whole == 0 ? 0 : Math.round(part * 100f / whole);
    }

    /** 数字转字符串：12.0 -> 12，1.2 -> 1.2 */
    private String plain(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).stripTrailingZeros().toPlainString();
    }
}
