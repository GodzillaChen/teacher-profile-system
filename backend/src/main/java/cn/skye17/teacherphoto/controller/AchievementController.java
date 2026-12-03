// @author skye17
// 接口层：教科研成果（教师填报 + 管理端查询/审核 + PDF 资料上传下载）
//   GET    /api/achievements/emp-no/{empNo}          查询某教师成果（按登录人校验归属）
//   GET    /api/achievements?dept=&status=&category=  管理端查询（部门端强制本部门，校级可全校）
//   POST   /api/achievements                          教师填报（multipart：字段 + files[] 多份 PDF）
//   PUT    /api/achievements/{id}                     教师修改文字字段（仅待审核）
//   DELETE /api/achievements/{id}                     教师删除（仅待审核，级联删附件）
//   PUT    /api/achievements/{id}/audit               审核通过（校级/本部门管理者）
//   GET    /api/achievements/{id}/files               查询成果附件列表（校验归属）
//   POST   /api/achievements/{id}/files               追加 PDF（multipart files[]，仅待审核）
//   DELETE /api/achievements/{id}/files/{fileId}      删除单个附件（至少保留一份）
//   GET    /api/achievements/files/{fileId}/download  下载 PDF（校验归属）
// 身份统一取自登录态 AuthContext：教师写操作强制使用当前账号 empNo，无法伪造他人工号。
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.config.UploadProperties;
import cn.skye17.teacherphoto.entity.Achievement;
import cn.skye17.teacherphoto.entity.AchievementFile;
import cn.skye17.teacherphoto.service.AchievementService;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/achievements")
@RequiredArgsConstructor
public class AchievementController {

    private final AchievementService achievementService;
    private final UploadProperties uploadProperties;

    /**
     * 查询某教师的成果（校级全校 / 部门管理者本部门 / 教师本人）
     * 示例：GET /api/achievements/emp-no/T001
     */
    @GetMapping("/emp-no/{empNo}")
    public Result<List<Achievement>> listMine(@PathVariable String empNo) {
        return Result.ok(achievementService.listByEmpNo(empNo, AuthContext.getUserId()));
    }

    /**
     * 管理端查询（部门端强制本部门，校级不传 dept 查全校）
     * 示例：GET /api/achievements?dept=数字信息与服务&status=待审核&category=科研成果
     */
    @GetMapping
    public Result<List<Achievement>> listForManage(@RequestParam(required = false) String dept,
                                                   @RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String category) {
        return Result.ok(achievementService.listForManage(AuthContext.getUserId(), dept, status, category));
    }

    /**
     * 教师填报新成果（multipart 表单：成果字段 + 多份 PDF 资料）
     * empNo 强制取当前登录账号关联的教师工号，前端传什么都不采信
     * 示例字段：category/type/subType/title/achieveDate/content + files（多个）
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> add(@RequestParam String category,
                            @RequestParam String type,
                            @RequestParam(required = false) String subType,
                            @RequestParam String title,
                            @RequestParam(required = false) String content,
                            @RequestParam(required = false) String achieveDate,
                            @RequestParam("files") MultipartFile[] files) {
        Achievement achievement = new Achievement();
        achievement.setEmpNo(AuthContext.requireEmpNo());
        achievement.setCategory(category);
        achievement.setType(type);
        achievement.setSubType(subType);
        achievement.setTitle(title);
        achievement.setContent(content);
        achievement.setAchieveDate(achieveDate);
        achievementService.add(achievement, files);
        return Result.ok(null);
    }

    /**
     * 教师修改自己的成果文字字段（仅待审核可改）
     * empNo 强制取当前登录账号，请求体里带了别人的工号也无效
     * 示例请求体：{ "category": "科研成果", "type": "课题",
     *              "subType": "市级课题", "title": "yyy", "achieveDate": "2026-03" }
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Achievement achievement) {
        achievement.setEmpNo(AuthContext.requireEmpNo());
        achievementService.update(id, achievement);
        return Result.ok(null);
    }

    /**
     * 教师删除自己的成果（仅待审核可删，级联删附件）
     * 示例：DELETE /api/achievements/3
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        achievementService.delete(id, AuthContext.requireEmpNo());
        return Result.ok(null);
    }

    /**
     * 审核通过（校级审全校，部门管理者审本部门）
     * 示例：PUT /api/achievements/3/audit
     */
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id) {
        achievementService.audit(id, AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 审核驳回（原因必填，教师可修改后重新提交）
     * 示例请求体：{ "reason": "缺少立项证明材料" }
     */
    @PutMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object reason = body.get("reason");
        achievementService.reject(id, reason == null ? null : String.valueOf(reason), AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 查询某成果的全部附件
     * 示例：GET /api/achievements/3/files
     */
    @GetMapping("/{id}/files")
    public Result<List<AchievementFile>> listFiles(@PathVariable Long id) {
        return Result.ok(achievementService.listFiles(id, AuthContext.getUserId()));
    }

    /**
     * 教师为「待审核」成果追加 PDF 资料
     * 示例：POST /api/achievements/3/files （multipart files[]）
     */
    @PostMapping(value = "/{id}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> addFiles(@PathVariable Long id,
                                 @RequestParam("files") MultipartFile[] files) {
        achievementService.addFiles(id, AuthContext.requireEmpNo(), files);
        return Result.ok(null);
    }

    /**
     * 教师删除「待审核」成果的某个附件（至少保留一份）
     * 示例：DELETE /api/achievements/3/files/5
     */
    @DeleteMapping("/{id}/files/{fileId}")
    public Result<Void> deleteFile(@PathVariable Long id,
                                   @PathVariable Long fileId) {
        achievementService.deleteFile(id, fileId, AuthContext.requireEmpNo());
        return Result.ok(null);
    }

    /**
     * 下载 PDF 附件（按附件主键）
     * 示例：GET /api/achievements/files/5/download?token=xxx
     */
    @GetMapping("/files/{fileId}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long fileId) {
        AchievementFile file = achievementService.getFile(fileId, AuthContext.getUserId());
        try {
            Path path = Paths.get(uploadProperties.getUploadDir(), "achievement", file.getFilePath());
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
