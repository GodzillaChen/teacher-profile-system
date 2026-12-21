// @author skye17
// 教科研成果业务层实现：
//   教师：填报/修改/删除自己的成果（仅「待审核」可改删，已审核锁定），成果需附 PDF 资料
//   审核：单级·人事终审（hr/admin 具备 achievement:audit，dept 无审核权）
//        状态流转 待审核 → 已审核 / 已驳回，并在业务表与 t_audit_record 双写留痕
// 写操作统一 @CacheEvict 清空 achievement 缓存，保证教师端查询立刻看到最新数据
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.config.UploadProperties;
import cn.skye17.teacherphoto.entity.Achievement;
import cn.skye17.teacherphoto.entity.AchievementFile;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.AchievementFileMapper;
import cn.skye17.teacherphoto.mapper.AchievementMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.service.AchievementService;
import cn.skye17.teacherphoto.support.AuditRecorder;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AchievementServiceImpl implements AchievementService {

    private final AchievementMapper achievementMapper;
    private final AchievementFileMapper achievementFileMapper;
    private final TeacherMapper teacherMapper;
    private final UploadProperties uploadProperties;
    private final PermissionGuard permissionGuard;
    private final AuditRecorder auditRecorder;

    /** 三大类 */
    private static final Set<String> VALID_CATEGORIES = Set.of("教学成果", "科研成果", "教研成果");
    /** 六种成果分类 */
    private static final Set<String> VALID_TYPES = Set.of("课题", "论文", "专利", "竞赛", "精品课", "其他");
    /** 课题细分（按真实课题立项层级） */
    private static final Set<String> TOPIC_SUBTYPES = Set.of("校级课题", "区级课题", "市级课题", "省级课题", "国家级课题");
    /** 竞赛细分 */
    private static final Set<String> COMPETITION_SUBTYPES = Set.of("个人竞赛", "带学生竞赛");

    @Override
    public List<Achievement> listByEmpNo(String empNo, String operatorId) {
        if (isBlank(empNo)) {
            throw new IllegalArgumentException("工号不能为空");
        }
        String targetEmpNo = empNo.trim();
        // 权限隔离：校级/人事全校 / 部门管理者本部门 / 教师仅本人
        permissionGuard.assertTeacher(Permission.ACHIEVEMENT_READ, targetEmpNo);
        List<Achievement> list = achievementMapper.selectList(new LambdaQueryWrapper<Achievement>()
                .eq(Achievement::getEmpNo, targetEmpNo)
                .orderByDesc(Achievement::getId));
        fillFileCount(list);
        return list;
    }

    @Override
    public List<Achievement> listForManage(String operatorId, String dept, String status, String category) {
        // 权限隔离：部门管理者强制按其所属部门查询，忽略前端传入的 dept；校级/人事可全校或指定部门
        String targetDept = permissionGuard.scopeDept(Permission.ACHIEVEMENT_READ, dept);
        // 管理端列表不缓存：审核/填报后必须立刻看到最新状态
        List<Achievement> list = achievementMapper.selectForManage(
                targetDept, blankToNull(status), blankToNull(category));
        fillFileCount(list);
        return list;
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void add(Achievement achievement, MultipartFile[] files) {
        if (achievement == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        // 1. 必填校验：工号/大类/分类/成果名称
        if (isBlank(achievement.getEmpNo()) || isBlank(achievement.getCategory())
                || isBlank(achievement.getType()) || isBlank(achievement.getTitle())) {
            throw new IllegalArgumentException("工号、成果类别、分类、成果名称均为必填项");
        }
        // 2. 分类体系合法性校验（含细分联动）
        validateClassify(achievement);
        // 3. 工号必须是真实教师（防止伪造他人档案）
        Teacher teacher = teacherMapper.selectOne(new LambdaQueryWrapper<Teacher>()
                .eq(Teacher::getEmpNo, achievement.getEmpNo().trim()));
        if (teacher == null) {
            throw new IllegalArgumentException("工号不存在，请使用本人账号填报");
        }
        // 4. 资料必须上传且全部为 PDF（必填≥1份）
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请上传至少一份 PDF 资料");
        }
        // 5. 新成果一律「待审核」，主键交给数据库自增
        achievement.setId(null);
        achievement.setStatus("待审核");
        achievementMapper.insert(achievement);
        // 6. 保存 PDF 附件
        for (MultipartFile file : files) {
            savePdf(achievement.getId(), file);
        }
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void update(Long id, Achievement achievement) {
        if (achievement == null || isBlank(achievement.getTitle())) {
            throw new IllegalArgumentException("成果名称不能为空");
        }
        Achievement old = requireOwn(id, achievement.getEmpNo());
        // 已审核的成果锁定；待审核与已驳回都允许修改，修改后重新进入待审核并清空驳回原因
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的成果不可修改");
        }
        validateClassify(achievement);
        // 只更新允许填报的字段；状态由审核流程流转，教师不可自行修改
        old.setCategory(achievement.getCategory());
        old.setType(achievement.getType());
        old.setSubType(achievement.getSubType());
        old.setTitle(achievement.getTitle().trim());
        old.setContent(achievement.getContent());
        old.setAchieveDate(achievement.getAchieveDate());
        old.setStatus("待审核");
        old.setAuditRemark(null);
        achievementMapper.updateById(old);
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void delete(Long id, String empNo) {
        Achievement old = requireOwn(id, empNo);
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的成果不可删除");
        }
        // 级联删除附件（先删磁盘文件，再删表记录）
        List<AchievementFile> files = achievementFileMapper.selectList(
                new LambdaQueryWrapper<AchievementFile>().eq(AchievementFile::getAchievementId, id));
        for (AchievementFile f : files) {
            deletePhysicalFile(f);
            achievementFileMapper.deleteById(f.getId());
        }
        achievementMapper.deleteById(id);
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void audit(Long id, String operatorId) {
        // 1. 权限点校验：仅 hr / admin 具备 achievement:audit，部门管理者直接 403
        User operator = permissionGuard.require(Permission.ACHIEVEMENT_AUDIT);
        // 2. 成果必须存在且仍处于待审核
        Achievement achievement = achievementMapper.selectById(id);
        if (achievement == null) {
            throw new IllegalArgumentException("成果不存在，可能已被删除");
        }
        if (!"待审核".equals(achievement.getStatus())) {
            throw new IllegalArgumentException("该成果已审核，无需重复操作");
        }
        // 3. 通过审核：业务表记「最近一次审核人」，流水表记完整留痕
        achievement.setStatus("已审核");
        achievement.setAuditBy(operator.getUserId());
        achievement.setAuditByRole(operator.getRole());
        achievement.setAuditTime(LocalDateTime.now());
        achievementMapper.updateById(achievement);
        auditRecorder.record(AuditRecorder.BIZ_ACHIEVEMENT, achievement.getId(), achievement.getEmpNo(),
                AuditRecorder.ACTION_APPROVE, "待审核", "已审核", operator, null);
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void reject(Long id, String reason, String operatorId) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("请填写驳回原因");
        }
        String remark = reason.trim();
        if (remark.length() > 200) {
            throw new IllegalArgumentException("驳回原因不能超过 200 字");
        }
        // 1. 权限点校验：仅 hr / admin 具备 achievement:audit
        User operator = permissionGuard.require(Permission.ACHIEVEMENT_AUDIT);
        // 2. 成果必须存在且仍处于待审核
        Achievement achievement = achievementMapper.selectById(id);
        if (achievement == null) {
            throw new IllegalArgumentException("成果不存在，可能已被删除");
        }
        if (!"待审核".equals(achievement.getStatus())) {
            throw new IllegalArgumentException("该成果不在待审核状态，无法驳回");
        }
        // 3. 记录驳回原因，教师修改后重新提交会回到待审核并清空原因；流水保留本次驳回
        achievement.setStatus("已驳回");
        achievement.setAuditRemark(remark);
        achievement.setAuditBy(operator.getUserId());
        achievement.setAuditByRole(operator.getRole());
        achievement.setAuditTime(LocalDateTime.now());
        achievementMapper.updateById(achievement);
        auditRecorder.record(AuditRecorder.BIZ_ACHIEVEMENT, achievement.getId(), achievement.getEmpNo(),
                AuditRecorder.ACTION_REJECT, "待审核", "已驳回", operator, remark);
    }

    /** 待审核 / 已驳回 允许教师修改或删除 */
    private boolean canEdit(String status) {
        return "待审核".equals(status) || "已驳回".equals(status);
    }

    @Override
    public List<AchievementFile> listFiles(Long achievementId, String operatorId) {
        if (achievementId == null) {
            throw new IllegalArgumentException("缺少成果编号");
        }
        Achievement achievement = achievementMapper.selectById(achievementId);
        if (achievement == null) {
            throw new IllegalArgumentException("成果不存在，可能已被删除");
        }
        permissionGuard.assertTeacher(Permission.ACHIEVEMENT_READ, achievement.getEmpNo());
        return achievementFileMapper.selectList(new LambdaQueryWrapper<AchievementFile>()
                .eq(AchievementFile::getAchievementId, achievementId)
                .orderByAsc(AchievementFile::getId));
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void addFiles(Long achievementId, String empNo, MultipartFile[] files) {
        Achievement old = requireOwn(achievementId, empNo);
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的成果不可追加资料");
        }
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请选择要上传的 PDF 资料");
        }
        for (MultipartFile file : files) {
            savePdf(achievementId, file);
        }
    }

    @Override
    @CacheEvict(cacheNames = {"achievement", "score", "deptStats"}, allEntries = true)
    public void deleteFile(Long achievementId, Long fileId, String empNo) {
        Achievement old = requireOwn(achievementId, empNo);
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的成果不可删除资料");
        }
        if (fileId == null) {
            throw new IllegalArgumentException("缺少附件编号");
        }
        AchievementFile file = achievementFileMapper.selectById(fileId);
        if (file == null || !Objects.equals(file.getAchievementId(), achievementId)) {
            throw new IllegalArgumentException("附件不存在");
        }
        // 必填约束：至少保留一份资料
        long count = achievementFileMapper.selectCount(new LambdaQueryWrapper<AchievementFile>()
                .eq(AchievementFile::getAchievementId, achievementId));
        if (count <= 1) {
            throw new IllegalArgumentException("至少保留一份 PDF 资料");
        }
        deletePhysicalFile(file);
        achievementFileMapper.deleteById(fileId);
    }

    @Override
    public AchievementFile getFile(Long fileId, String operatorId) {
        if (fileId == null) {
            throw new IllegalArgumentException("缺少附件编号");
        }
        AchievementFile file = achievementFileMapper.selectById(fileId);
        if (file == null) {
            throw new IllegalArgumentException("附件不存在，可能已被删除");
        }
        Achievement achievement = achievementMapper.selectById(file.getAchievementId());
        if (achievement == null) {
            throw new IllegalArgumentException("成果不存在，可能已被删除");
        }
        permissionGuard.assertTeacher(Permission.ACHIEVEMENT_READ, achievement.getEmpNo());
        return file;
    }

    // ===================== 内部工具方法 =====================

    /** 校验成果存在且属于该教师（empNo 必须匹配），返回原记录 */
    private Achievement requireOwn(Long id, String empNo) {
        if (id == null || isBlank(empNo)) {
            throw new IllegalArgumentException("缺少成果编号或工号");
        }
        Achievement old = achievementMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("成果不存在，可能已被删除");
        }
        if (!Objects.equals(old.getEmpNo(), empNo.trim())) {
            throw new ForbiddenException("只能操作本人填报的成果");
        }
        return old;
    }

    /** 分类体系校验：大类/分类取值合法；课题、竞赛必须带合法细分，其余分类细分留空 */
    private void validateClassify(Achievement achievement) {
        if (!VALID_CATEGORIES.contains(achievement.getCategory())) {
            throw new IllegalArgumentException("成果类别必须是：教学成果/科研成果/教研成果");
        }
        if (!VALID_TYPES.contains(achievement.getType())) {
            throw new IllegalArgumentException("分类必须是：课题/论文/专利/竞赛/精品课/其他");
        }
        String subType = achievement.getSubType();
        if ("课题".equals(achievement.getType())) {
            if (isBlank(subType) || !TOPIC_SUBTYPES.contains(subType)) {
                throw new IllegalArgumentException("请选择课题级别（校级/区级/市级/省级/国家级课题）");
            }
        } else if ("竞赛".equals(achievement.getType())) {
            if (isBlank(subType) || !COMPETITION_SUBTYPES.contains(subType)) {
                throw new IllegalArgumentException("请选择竞赛类型（个人竞赛/带学生竞赛）");
            }
        } else {
            achievement.setSubType(null); // 其余分类无细分
        }
    }

    /** 校验并保存单个 PDF：扩展名 + 文件头（%PDF 魔数）双重校验，存储文件名用 UUID 防冲突 */
    private void savePdf(Long achievementId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("存在空文件，请重新选择");
        }
        String original = file.getOriginalFilename();
        if (original == null || !original.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("仅支持 PDF 格式资料：" + original);
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("读取上传文件失败：" + original);
        }
        if (bytes.length < 4 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F') {
            throw new IllegalArgumentException("文件内容不是有效的 PDF：" + original);
        }
        String storedName = UUID.randomUUID().toString() + ".pdf";
        try {
            Path dir = Paths.get(uploadProperties.getUploadDir(), "achievement");
            Files.createDirectories(dir);
            Files.write(dir.resolve(storedName), bytes);
        } catch (IOException e) {
            throw new IllegalStateException("保存文件失败，请稍后重试");
        }
        AchievementFile entity = new AchievementFile();
        entity.setAchievementId(achievementId);
        entity.setFileName(original);
        entity.setFilePath(storedName);
        entity.setFileSize((long) bytes.length);
        achievementFileMapper.insert(entity);
    }

    /** 删除磁盘上的附件文件（不存在则忽略） */
    private void deletePhysicalFile(AchievementFile file) {
        try {
            Path path = Paths.get(uploadProperties.getUploadDir(), "achievement", file.getFilePath());
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 磁盘文件缺失不影响删除表记录
        }
    }

    /** 批量填充成果的附件数量（列表展示用） */
    private void fillFileCount(List<Achievement> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> ids = list.stream().map(Achievement::getId).collect(Collectors.toList());
        Map<Long, Integer> counts = new HashMap<>();
        for (Map<String, Object> row : achievementMapper.countFiles(ids)) {
            Long aid = ((Number) row.get("achievementId")).longValue();
            Integer cnt = ((Number) row.get("cnt")).intValue();
            counts.put(aid, cnt);
        }
        for (Achievement a : list) {
            a.setFileCount(counts.getOrDefault(a.getId(), 0));
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** 空串/空白统一转 null，方便 mapper 里的 <if> 判断与传参 */
    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
