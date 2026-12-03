// @author skye17
// 继续教育记录业务接口
//   教师：上报自己的继续教育学习记录（必须附 PDF 凭证），待审核可改删，已审核只读
//   管理端：部门管理者（二级权限）审本部门，校级审全校
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.EduRecord;
import cn.skye17.teacherphoto.entity.EduRecordFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface EduRecordService {

    /**
     * 查询某教师的继续教育记录
     * @param empNo      目标教师工号
     * @param operatorId 操作人登录工号（校级查全校 / 部门管理者查本部门 / 教师仅本人）
     */
    List<EduRecord> listByEmpNo(String empNo, String operatorId);

    /** 管理端查询（operatorId 必传：部门管理者强制只查本部门，校级可按 dept 过滤或查全校） */
    List<EduRecord> listForManage(String operatorId, String dept, String status);

    /** 教师上报（含至少一份 PDF） */
    void add(EduRecord record, MultipartFile[] files);

    /** 教师修改（「待审核」或「已驳回」可改，修改后回到待审核并清空驳回原因） */
    void update(Long id, EduRecord record);

    /** 教师删除（「待审核」或「已驳回」可删，级联删附件） */
    void delete(Long id, String empNo);

    /** 审核通过（部门管理者审本部门 / 校级审全校） */
    void audit(Long id, String operatorId);

    /** 审核驳回：记录原因，教师可修改后重新提交 */
    void reject(Long id, String reason, String operatorId);

    /** 某条记录的附件列表（按操作人校验：本人 / 本部门 / 全校） */
    List<EduRecordFile> listFiles(Long recordId, String operatorId);

    /** 追加 PDF（仅待审核） */
    void addFiles(Long recordId, String empNo, MultipartFile[] files);

    /** 删除单个附件（至少保留一份） */
    void deleteFile(Long recordId, Long fileId, String empNo);

    /** 下载用：按附件主键取记录（需校验操作人是否有权查看该记录） */
    EduRecordFile getFile(Long fileId, String operatorId);
}
