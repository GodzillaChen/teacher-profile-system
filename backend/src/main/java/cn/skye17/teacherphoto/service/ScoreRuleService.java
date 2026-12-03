// @author skye17
// 四维评分规则引擎（教学实绩 / 科研产出 / 教研发展 / 专业成长）
// 设计原则：规则全部来自真实业务数据，可解释、可追溯，每项满分 100 分
//   数据来源：t_training（培训学时）、t_achievement（教科研成果，只计已审核）、
//             t_plan_task（计划任务完成率）、t_teacher（学历/职称/教师资格证）
//   师德师风不在此计算，由 EthicsScoreSupport 统一按一票否决规则处理（100 / 0）
//
// 规则明细（每项最终 clamp 到 0~100，保留 1 位小数）：
//   【教学实绩】基础 60
//       教学能力培训已完成学时 × 0.5（封顶 +25）
//       已审核教学成果每项 +6（封顶 +15）
//       持教师资格证 +5
//   【科研产出】基础 62
//       已审核科研成果：课题15/专利12/论文10/竞赛10/精品课8/其他6，按级别系数
//         （国家级1.6 / 省级1.4 / 市级1.2 / 区级1.1 / 校级1.0），封顶 +30
//       教研科研类培训已完成学时 × 0.3（封顶 +8）
//   【教研发展】基础 62
//       已审核教研成果每项 +8（封顶 +28）
//       教研科研类培训已完成学时 × 0.4（封顶 +10）
//   【专业成长】基础 50
//       培训已完成学时 / 年度目标 72 学时 × 30（封顶 +30）
//       学历：博士 +12 / 硕士（研究生）+8 / 本科 +4
//       职称：教授 +15 / 副教授 +10 / 高级讲师（小教高级）+8 / 讲师 +7 / 助理讲师或助教 +4
//       企业实践已完成学时 × 0.15（封顶 +12）
//       计划任务完成率 × 10
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.Teacher;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface ScoreRuleService {

    /** 计算单个教师的四维规则分：维度名 -> 分数（不含师德师风） */
    Map<String, Double> compute(Teacher teacher);

    /** 批量计算：empNo -> (维度名 -> 分数)，内部一次性加载培训/成果/任务，避免 N+1 查询 */
    Map<String, Map<String, Double>> computeAll(List<Teacher> teachers);

    /**
     * 批量计算"截至某日期"的累计规则分：成长分析按学期回溯时使用，
     * 只统计该学期末之前发生的培训、成果与计划任务
     */
    Map<String, Map<String, Double>> computeAllUpTo(List<Teacher> teachers, LocalDate endInclusive);
}
