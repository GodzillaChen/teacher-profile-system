// @author skye17
// 接口层：继续教育记录（教师上报 + 二级权限审核 + PDF 凭证上传下载）
//   GET    /api/edu-records/emp-no/{empNo}          查询某教师记录（按登录人校验归属）
//   GET    /api/edu-records?dept=&status=           管理端查询（部门端强制本部门）
//   POST   /api/edu-records                         教师上报（multipart：字段 + files[]）
//   PUT    /api/edu-records/{id}                    教师修改（仅待审核）
//   DELETE /api/edu-records/{id}                    教师删除（仅待审核）
//   PUT    /api/edu-records/{id}/audit              审核通过（二级权限/校级）
//   GET    /api/edu-records/{id}/files              附件列表（校验归属）
//   POST   /api/edu-records/{id}/files              追加 PDF（仅待审核）
//   DELETE /api/edu-records/{id}/files/{fileId}     删除附件（至少保留一份）
//   GET    /api/edu-records/files/{fileId}/download 下载 PDF（校验归属）
// 身份统一取自登录态 AuthContext：教师写操作强制使用当前账号 empNo。
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.config.UploadProperties;
import cn.skye17.teacherphoto.entity.EduRecord;
import cn.skye17.teacherphoto.entity.EduRecordFile;
import cn.skye17.teacherphoto.service.EduRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/edu-records")
@RequiredArgsConstructor
public class EduRecordController {

    private final EduRecordService eduRecordService;
    private final UploadProperties uploadProperties;

    /** 查询某教师的继续教育记录（校级全校 / 部门管理者本部门 / 教师本人） */
    @GetMapping("/emp-no/{empNo}")
    public Result<List<EduRecord>> listMine(@PathVariable String empNo) {
        return Result.ok(eduRecordService.listByEmpNo(empNo, AuthContext.getUserId()));
    }

    /** 管理端查询（登录人必为管理账号：部门管理者强制本部门，校级可全校） */
    @GetMapping
    public Result<List<EduRecord>> listForManage(@RequestParam(required = false) String dept,
                                                 @RequestParam(required = false) String status) {
        return Result.ok(eduRecordService.listForManage(AuthContext.getUserId(), dept, status));
    }

    /** 教师上报：字段 + 至少一份 PDF（empNo 强制取当前登录账号） */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> add(@RequestParam String content,
                            @RequestParam String platform,
                            @RequestParam BigDecimal hours,
                            @RequestParam String hourType,
                            @RequestParam String mode,
                            @RequestPart(value = "files", required = false) MultipartFile[] files) {
        EduRecord record = new EduRecord();
        record.setEmpNo(AuthContext.requireEmpNo());
        record.setContent(content);
        record.setPlatform(platform);
        record.setHours(hours);
        record.setHourType(hourType);
        record.setMode(mode);
        eduRecordService.add(record, files);
        return Result.ok(null);
    }

    /** 教师修改（仅待审核；empNo 强制取当前登录账号） */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody EduRecord record) {
        record.setEmpNo(AuthContext.requireEmpNo());
        eduRecordService.update(id, record);
        return Result.ok(null);
    }

    /** 教师删除（仅待审核） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        eduRecordService.delete(id, AuthContext.requireEmpNo());
        return Result.ok(null);
    }

    /** 审核通过：部门管理者（二级权限）审本部门，校级审全校 */
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id) {
        eduRecordService.audit(id, AuthContext.getUserId());
        return Result.ok(null);
    }

    /** 审核驳回：请求体 { "reason": "凭证不清晰" }，教师可修改后重新提交 */
    @PutMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object reason = body.get("reason");
        eduRecordService.reject(id, reason == null ? null : String.valueOf(reason), AuthContext.getUserId());
        return Result.ok(null);
    }

    @GetMapping("/{id}/files")
    public Result<List<EduRecordFile>> listFiles(@PathVariable Long id) {
        return Result.ok(eduRecordService.listFiles(id, AuthContext.getUserId()));
    }

    @PostMapping(value = "/{id}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> addFiles(@PathVariable Long id,
                                 @RequestPart(value = "files", required = false) MultipartFile[] files) {
        eduRecordService.addFiles(id, AuthContext.requireEmpNo(), files);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}/files/{fileId}")
    public Result<Void> deleteFile(@PathVariable Long id,
                                   @PathVariable Long fileId) {
        eduRecordService.deleteFile(id, fileId, AuthContext.requireEmpNo());
        return Result.ok(null);
    }

    /** 下载 PDF 凭证（前端以 ?token= 形式携带登录态） */
    @GetMapping("/files/{fileId}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long fileId) {
        EduRecordFile file = eduRecordService.getFile(fileId, AuthContext.getUserId());
        try {
            Path path = Paths.get(uploadProperties.getUploadDir(), "edu", file.getFilePath());
            byte[] bytes = Files.readAllBytes(path);
            String encoded = URLEncoder.encode(file.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                    .body(bytes);
        } catch (IOException e) {
            throw new IllegalStateException("读取附件文件失败，可能已被删除");
        }
    }
}
