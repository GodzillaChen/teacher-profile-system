// @author skye17
// 评分业务层接口：查询 + 管理端手工评分维护
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.Score;

import java.math.BigDecimal;
import java.util.List;

public interface ScoreService {

    /**
     * 查询某位教师的各维度得分
     * @param empNo  教师工号
     * @param period 评价周期（可选，为空则返回该教师全部周期的记录）
     */
    List<Score> listByEmpNo(String empNo, String period);

    /**
     * 保存手工评分（同一教师 + 维度 + 周期存在则覆盖，标记 manual=1）
     * 师德师风维度禁止手工录入，仍由一票否决规则统一给出 0/100
     */
    Score saveManual(String empNo, String dimName, BigDecimal score, String period);

    /** 修改手工评分（仅 manual=1 的记录） */
    void updateManual(Long id, BigDecimal score);

    /** 删除手工评分（仅 manual=1 的记录，删除后该维度回到规则计算） */
    void deleteManual(Long id);
}
