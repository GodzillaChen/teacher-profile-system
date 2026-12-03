// @author skye17
// 计划任务业务层：按工号查询任务清单
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.PlanTask;

import java.util.List;

public interface PlanTaskService {

    /**
     * 查询某位教师的计划任务（按截止时间升序）
     * @param empNo 教师工号
     */
    List<PlanTask> listByEmpNo(String empNo);

    /**
     * 教师新增自己的计划任务（名称 + 计划完成时间 + 状态）
     * @param task 任务信息（empNo/title/deadline/status 必填）
     */
    void addTask(PlanTask task);

    /**
     * 教师修改自己的计划任务（名称 / 计划完成时间 / 状态）
     * @param id   任务主键
     * @param task 新的任务信息（empNo 必须与任务原属教师一致）
     */
    void updateTask(Long id, PlanTask task);

    /**
     * 教师删除自己的计划任务
     * @param id    任务主键
     * @param empNo 操作教师工号（任务必须属于该教师才允许删除）
     */
    void deleteTask(Long id, String empNo);
}
