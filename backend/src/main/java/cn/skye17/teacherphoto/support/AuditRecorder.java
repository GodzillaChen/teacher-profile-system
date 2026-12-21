// @author skye17
// 审核流水写入器：成果与继续教育共用同一套留痕口径
// 业务表只记"最近一次审核人"，这里补一条不可变流水，驳回→重提→再驳回才可追溯
package cn.skye17.teacherphoto.support;

import cn.skye17.teacherphoto.entity.AuditRecord;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.AuditRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuditRecorder {

    /** 业务类型：教科研成果 */
    public static final String BIZ_ACHIEVEMENT = "achievement";
    /** 业务类型：继续教育记录 */
    public static final String BIZ_EDU_RECORD = "edu_record";

    /** 动作：审核通过 */
    public static final String ACTION_APPROVE = "APPROVE";
    /** 动作：审核驳回 */
    public static final String ACTION_REJECT = "REJECT";

    private final AuditRecordMapper auditRecordMapper;

    /**
     * 落一条审核流水（角色/部门存快照，账号后来被调整也能解释历史）
     * 流水写入失败不影响主业务：审核结果已经落库，丢一条流水比回滚审核更可接受
     */
    public void record(String bizType, Long bizId, String empNo, String action,
                       String fromStatus, String toStatus, User auditor, String remark) {
        AuditRecord record = new AuditRecord();
        record.setBizType(bizType);
        record.setBizId(bizId);
        record.setEmpNo(empNo);
        record.setAction(action);
        record.setFromStatus(fromStatus);
        record.setToStatus(toStatus);
        record.setAuditorId(auditor.getUserId());
        record.setAuditorName(auditor.getName());
        record.setAuditorRole(auditor.getRole());
        record.setAuditorDept(auditor.getDept());
        record.setRemark(remark);
        auditRecordMapper.insert(record);
    }
}
