// @author skye17
// 操作日志业务接口：写入日志 + 管理端分页查询
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.OperationLog;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

public interface OperationLogService {

    /** 写入一条操作日志（失败不影响业务请求） */
    void record(OperationLog log);

    /** 管理端分页查询（仅校级管理员），支持操作人、操作类型、结果、日期范围筛选 */
    Page<OperationLog> page(String operatorId, int pageNum, int pageSize,
                            String userId, String action, String result,
                            String startDate, String endDate);

    /** 日志中出现过的操作类型，用于前端下拉筛选（仅校级管理员） */
    List<String> actions(String operatorId);
}
