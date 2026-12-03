// @author skye17
// 培训业务层：按工号查询培训记录 + 管理端维护（增删改）
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.dto.TrainingProfileDTO;
import cn.skye17.teacherphoto.entity.Training;

import java.util.List;

public interface TrainingService {

    /**
     * 查询某位教师的培训画像数据
     * @param empNo 教师工号
     * @return 年份对比 / 概览 / 学时汇总 / 分类汇总 / 成长轨迹
     */
    TrainingProfileDTO getProfile(String empNo);

    /** 查询某位教师的原始培训记录（数据维护页列表） */
    List<Training> listByEmpNo(String empNo);

    /** 新增培训记录（校级 / 本部门管理者） */
    void add(Training training);

    /** 修改培训记录（校级 / 本部门管理者） */
    void update(Long id, Training training);

    /** 删除培训记录（校级 / 本部门管理者） */
    void delete(Long id);
}
