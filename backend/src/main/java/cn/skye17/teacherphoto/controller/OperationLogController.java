// @author skye17
// 操作日志查询接口（仅校级管理员）
//   GET /api/operation-logs?pageNum=1&pageSize=15&userId=&action=&result=&startDate=&endDate=
//   GET /api/operation-logs/actions  查询操作类型下拉项
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.OperationLog;
import cn.skye17.teacherphoto.service.OperationLogService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/operation-logs")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogService operationLogService;

    /** 分页查询操作日志：操作人、操作类型、结果、日期范围均可筛选 */
    @GetMapping
    public Result<Page<OperationLog>> page(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "15") int pageSize,
                                           @RequestParam(required = false) String userId,
                                           @RequestParam(required = false) String action,
                                           @RequestParam(required = false) String result,
                                           @RequestParam(required = false) String startDate,
                                           @RequestParam(required = false) String endDate) {
        return Result.ok(operationLogService.page(AuthContext.getUserId(), pageNum, pageSize,
                userId, action, result, startDate, endDate));
    }

    /** 操作类型下拉项（数据库中已出现过的操作名称） */
    @GetMapping("/actions")
    public Result<List<String>> actions() {
        return Result.ok(operationLogService.actions(AuthContext.getUserId()));
    }
}
