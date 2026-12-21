// @author skye17
// 继续教育记录业务实现：上报 → 待审核 →（人事 hr / 校级 admin）审核通过或驳回
// 审核权单级归人事（edu:audit），部门管理者不参与审核；审核结果双写留痕
// PDF 校验规则与教科研成果一致：扩展名 + %PDF 魔数双重校验
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.config.UploadProperties;
import cn.skye17.teacherphoto.entity.EduRecord;
import cn.skye17.teacherphoto.entity.EduRecordFile;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.EduRecordFileMapper;
import cn.skye17.teacherphoto.mapper.EduRecordMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.service.EduRecordService;
import cn.skye17.teacherphoto.support.AuditRecorder;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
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
public class EduRecordServiceImpl implements EduRecordService {

    private final EduRecordMapper eduRecordMapper;
    private final EduRecordFileMapper eduRecordFileMapper;
    private final TeacherMapper teacherMapper;
    private final UploadProperties uploadProperties;
    private final PermissionGuard permissionGuard;
    private final AuditRecorder auditRecorder;

    /** 学时性质选项（与前端下拉一致） */
    private static final Set<String> HOUR_TYPES = Set.of("公共", "专业");
    /** 学习方式选项 */
    private static final Set<String> MODES = Set.of("线上", "线下");

    @Override
    public List<EduRecord> listByEmpNo(String empNo, String operatorId) {
        if (isBlank(empNo)) {
            throw new IllegalArgumentException("工号不能为空");
        }
        String targetEmpNo = empNo.trim();
        // 权限隔离：校级/人事全校 / 部门管理者本部门 / 教师仅本人
        permissionGuard.assertTeacher(Permission.EDU_READ, targetEmpNo);
        List<EduRecord> list = eduRecordMapper.selectList(new LambdaQueryWrapper<EduRecord>()
                .eq(EduRecord::getEmpNo, targetEmpNo)
                .orderByDesc(EduRecord::getId));
        fillFileCount(list);
        return list;
    }

    @Override
    public List<EduRecord> listForManage(String operatorId, String dept, String status) {
        // 权限隔离：部门管理者强制按其所属部门查询，忽略前端传入的 dept；校级/人事可全校或指定部门
        String targetDept = permissionGuard.scopeDept(Permission.EDU_READ, dept);
        List<EduRecord> list = eduRecordMapper.selectForManage(targetDept, blankToNull(status));
        fillFileCount(list);
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void add(EduRecord record, MultipartFile[] files) {
        if (record == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        validate(record);
        // 工号必须是真实教师
        Teacher teacher = teacherMapper.selectOne(new LambdaQueryWrapper<Teacher>()
                .eq(Teacher::getEmpNo, record.getEmpNo().trim()));
        if (teacher == null) {
            throw new IllegalArgumentException("工号不存在，请使用本人账号上报");
        }
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请上传至少一份 PDF 证明材料");
        }
        // 先校验全部附件，再落库：避免主记录插入后因附件非法留下"有记录无资料"的脏数据
        for (MultipartFile file : files) {
            validatePdf(file);
        }
        record.setId(null);
        record.setStatus("待审核");
        eduRecordMapper.insert(record);
        for (MultipartFile file : files) {
            savePdf(record.getId(), file);
        }
    }

    @Override
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void update(Long id, EduRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        EduRecord old = requireOwn(id, record.getEmpNo());
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的记录不可修改");
        }
        validate(record);
        old.setContent(record.getContent().trim());
        old.setPlatform(record.getPlatform().trim());
        old.setHours(record.getHours());
        old.setHourType(record.getHourType());
        old.setMode(record.getMode());
        // 驳回后修改视为重新提交：回到待审核并清空上一次驳回原因
        old.setStatus("待审核");
        old.setAuditRemark(null);
        eduRecordMapper.updateById(old);
    }

    @Override
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void delete(Long id, String empNo) {
        EduRecord old = requireOwn(id, empNo);
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的记录不可删除");
        }
        List<EduRecordFile> files = eduRecordFileMapper.selectList(
                new LambdaQueryWrapper<EduRecordFile>().eq(EduRecordFile::getRecordId, id));
        for (EduRecordFile f : files) {
            deletePhysicalFile(f);
            eduRecordFileMapper.deleteById(f.getId());
        }
        eduRecordMapper.deleteById(id);
    }

    @Override
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void audit(Long id, String operatorId) {
        // 1. 权限点校验：仅 hr / admin 具备 edu:audit，部门管理者直接 403
        User operator = permissionGuard.require(Permission.EDU_AUDIT);
        EduRecord record = eduRecordMapper.selectById(id);
        if (record == null) {
            throw new IllegalArgumentException("记录不存在，可能已被删除");
        }
        if (!"待审核".equals(record.getStatus())) {
            throw new IllegalArgumentException("该记录已审核，无需重复操作");
        }
        // 2. 通过审核：业务表记「最近一次审核人」，流水表记完整留痕
        record.setStatus("已审核");
        record.setAuditBy(operator.getUserId());
        record.setAuditByRole(operator.getRole());
        record.setAuditTime(LocalDateTime.now());
        eduRecordMapper.updateById(record);
        auditRecorder.record(AuditRecorder.BIZ_EDU_RECORD, record.getId(), record.getEmpNo(),
                AuditRecorder.ACTION_APPROVE, "待审核", "已审核", operator, null);
    }

    @Override
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void reject(Long id, String reason, String operatorId) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("请填写驳回原因");
        }
        String remark = reason.trim();
        if (remark.length() > 200) {
            throw new IllegalArgumentException("驳回原因不能超过 200 字");
        }
        User operator = permissionGuard.require(Permission.EDU_AUDIT);
        EduRecord record = eduRecordMapper.selectById(id);
        if (record == null) {
            throw new IllegalArgumentException("记录不存在，可能已被删除");
        }
        if (!"待审核".equals(record.getStatus())) {
            throw new IllegalArgumentException("该记录不在待审核状态，无法驳回");
        }
        record.setStatus("已驳回");
        record.setAuditRemark(remark);
        record.setAuditBy(operator.getUserId());
        record.setAuditByRole(operator.getRole());
        record.setAuditTime(LocalDateTime.now());
        eduRecordMapper.updateById(record);
        auditRecorder.record(AuditRecorder.BIZ_EDU_RECORD, record.getId(), record.getEmpNo(),
                AuditRecorder.ACTION_REJECT, "待审核", "已驳回", operator, remark);
    }

    /** 待审核 / 已驳回 允许教师修改或删除 */
    private boolean canEdit(String status) {
        return "待审核".equals(status) || "已驳回".equals(status);
    }

    @Override
    public List<EduRecordFile> listFiles(Long recordId, String operatorId) {
        if (recordId == null) {
            throw new IllegalArgumentException("缺少记录编号");
        }
        EduRecord record = eduRecordMapper.selectById(recordId);
        if (record == null) {
            throw new IllegalArgumentException("记录不存在，可能已被删除");
        }
        permissionGuard.assertTeacher(Permission.EDU_READ, record.getEmpNo());
        return eduRecordFileMapper.selectList(new LambdaQueryWrapper<EduRecordFile>()
                .eq(EduRecordFile::getRecordId, recordId)
                .orderByAsc(EduRecordFile::getId));
    }

    @Override
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void addFiles(Long recordId, String empNo, MultipartFile[] files) {
        EduRecord old = requireOwn(recordId, empNo);
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的记录不可追加资料");
        }
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请选择要上传的 PDF 资料");
        }
        for (MultipartFile file : files) {
            savePdf(recordId, file);
        }
    }

    @Override
    @CacheEvict(cacheNames = {"eduRecord", "training"}, allEntries = true)
    public void deleteFile(Long recordId, Long fileId, String empNo) {
        EduRecord old = requireOwn(recordId, empNo);
        if (!canEdit(old.getStatus())) {
            throw new IllegalArgumentException("已审核的记录不可删除资料");
        }
        if (fileId == null) {
            throw new IllegalArgumentException("缺少附件编号");
        }
        EduRecordFile file = eduRecordFileMapper.selectById(fileId);
        if (file == null || !Objects.equals(file.getRecordId(), recordId)) {
            throw new IllegalArgumentException("附件不存在");
        }
        long count = eduRecordFileMapper.selectCount(new LambdaQueryWrapper<EduRecordFile>()
                .eq(EduRecordFile::getRecordId, recordId));
        if (count <= 1) {
            throw new IllegalArgumentException("至少保留一份 PDF 证明材料");
        }
        deletePhysicalFile(file);
        eduRecordFileMapper.deleteById(fileId);
    }

    @Override
    public EduRecordFile getFile(Long fileId, String operatorId) {
        if (fileId == null) {
            throw new IllegalArgumentException("缺少附件编号");
        }
        EduRecordFile file = eduRecordFileMapper.selectById(fileId);
        if (file == null) {
            throw new IllegalArgumentException("附件不存在，可能已被删除");
        }
        EduRecord record = eduRecordMapper.selectById(file.getRecordId());
        if (record == null) {
            throw new IllegalArgumentException("记录不存在，可能已被删除");
        }
        permissionGuard.assertTeacher(Permission.EDU_READ, record.getEmpNo());
        return file;
    }

    // ===================== 内部方法 =====================

    /** 必填与选项校验 */
    private void validate(EduRecord r) {
        if (isBlank(r.getEmpNo())) {
            throw new IllegalArgumentException("工号不能为空");
        }
        if (isBlank(r.getContent())) {
            throw new IllegalArgumentException("请填写学习内容");
        }
        if (isBlank(r.getPlatform())) {
            throw new IllegalArgumentException("请填写平台/单位/机构");
        }
        if (r.getHours() == null || r.getHours().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("学时必须大于 0");
        }
        if (r.getHours().compareTo(BigDecimal.valueOf(999)) > 0) {
            throw new IllegalArgumentException("单条学时不能超过 999");
        }
        if (isBlank(r.getHourType()) || !HOUR_TYPES.contains(r.getHourType())) {
            throw new IllegalArgumentException("学时性质必须是：公共/专业");
        }
        if (isBlank(r.getMode()) || !MODES.contains(r.getMode())) {
            throw new IllegalArgumentException("学习方式必须是：线上/线下");
        }
    }

    private EduRecord requireOwn(Long id, String empNo) {
        if (id == null || isBlank(empNo)) {
            throw new IllegalArgumentException("缺少记录编号或工号");
        }
        EduRecord old = eduRecordMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("记录不存在，可能已被删除");
        }
        if (!Objects.equals(old.getEmpNo(), empNo.trim())) {
            throw new ForbiddenException("只能操作本人上报的记录");
        }
        return old;
    }

    /** 校验 PDF：扩展名 + 文件头（%PDF 魔数） */
    private void validatePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("存在空文件，请重新选择");
        }
        String original = file.getOriginalFilename();
        if (original == null || !original.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("仅支持 PDF 格式证明材料：" + original);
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
    }

    /** 保存 PDF：UUID 命名防冲突，存 uploads/edu/ */
    private void savePdf(Long recordId, MultipartFile file) {
        validatePdf(file);
        String original = file.getOriginalFilename();
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("读取上传文件失败：" + original);
        }
        String storedName = UUID.randomUUID().toString() + ".pdf";
        try {
            Path dir = Paths.get(uploadProperties.getUploadDir(), "edu");
            Files.createDirectories(dir);
            Files.write(dir.resolve(storedName), bytes);
        } catch (IOException e) {
            throw new IllegalStateException("保存文件失败，请稍后重试");
        }
        EduRecordFile entity = new EduRecordFile();
        entity.setRecordId(recordId);
        entity.setFileName(original);
        entity.setFilePath(storedName);
        entity.setFileSize((long) bytes.length);
        eduRecordFileMapper.insert(entity);
    }

    private void deletePhysicalFile(EduRecordFile file) {
        try {
            Files.deleteIfExists(Paths.get(uploadProperties.getUploadDir(), "edu", file.getFilePath()));
        } catch (IOException ignored) {
            // 磁盘文件缺失不影响删除表记录
        }
    }

    private void fillFileCount(List<EduRecord> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> ids = list.stream().map(EduRecord::getId).collect(Collectors.toList());
        Map<Long, Integer> counts = new HashMap<>();
        for (Map<String, Object> row : eduRecordMapper.countFiles(ids)) {
            Long rid = ((Number) row.get("recordId")).longValue();
            counts.put(rid, ((Number) row.get("cnt")).intValue());
        }
        for (EduRecord r : list) {
            r.setFileCount(counts.getOrDefault(r.getId(), 0));
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
