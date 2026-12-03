// @author skye17
// 教科研成果业务层：教师填报（增删改）+ 管理端查询与审核 + PDF 资料管理
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.Achievement;
import cn.skye17.teacherphoto.entity.AchievementFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AchievementService {

    /**
     * 查询某教师的成果（按填报时间倒序，含附件数量）
     * @param empNo      目标教师工号
     * @param operatorId 操作人登录工号（校级查全校 / 部门管理者查本部门 / 教师仅本人）
     */
    List<Achievement> listByEmpNo(String empNo, String operatorId);

    /**
     * 管理端查询（operatorId 必传：部门管理者强制只查本部门，校级可按 dept 过滤或查全校）
     * @param operatorId 操作人登录工号（后端校验角色并做部门隔离）
     * @param dept       部门名（仅校级生效；部门管理者会被强制覆盖为本部门）
     * @param status     状态筛选（空 = 全部）
     * @param category   大类筛选（空 = 全部）
     */
    List<Achievement> listForManage(String operatorId, String dept, String status, String category);

    /**
     * 教师填报新成果（默认「待审核」，工号必须是真实教师；必须上传至少一份 PDF 资料）
     * @param achievement 成果字段（不含主键）
     * @param files       PDF 资料（非空、至少一份、全部为 PDF）
     */
    void add(Achievement achievement, MultipartFile[] files);

    /** 教师修改自己的成果文字字段（「待审核」或「已驳回」可改，修改后自动回到待审核并清空驳回原因） */
    void update(Long id, Achievement achievement);

    /** 教师删除自己的成果（「待审核」或「已驳回」可删，同时级联删除附件） */
    void delete(Long id, String empNo);

    /**
     * 审核通过：校级可审全校，部门管理者只能审本部门教师的成果
     * @param id         成果主键
     * @param operatorId 操作人登录工号（后端校验其角色与部门归属）
     */
    void audit(Long id, String operatorId);

    /**
     * 审核驳回：状态置为「已驳回」并记录原因，教师可修改后重新提交
     * @param id         成果主键
     * @param reason     驳回原因（必填）
     * @param operatorId 操作人登录工号
     */
    void reject(Long id, String reason, String operatorId);

    /** 查询某成果的全部附件（按操作人校验：本人 / 本部门 / 全校） */
    List<AchievementFile> listFiles(Long achievementId, String operatorId);

    /** 教师为「待审核」成果追加 PDF 资料 */
    void addFiles(Long achievementId, String empNo, MultipartFile[] files);

    /** 教师删除「待审核」成果的某个附件（至少保留一份） */
    void deleteFile(Long achievementId, Long fileId, String empNo);

    /** 按附件主键查询（下载用，需校验操作人是否有权查看该成果） */
    AchievementFile getFile(Long fileId, String operatorId);
}
