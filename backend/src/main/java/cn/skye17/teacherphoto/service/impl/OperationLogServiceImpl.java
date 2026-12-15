// @author skye17
// 操作日志业务实现：写入日志 + 校级管理员分页查询
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.entity.OperationLog;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.OperationLogMapper;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.OperationLogService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OperationLogServiceImpl implements OperationLogService {

    private final OperationLogMapper operationLogMapper;
    private final UserMapper userMapper;

    @Override
    public void record(OperationLog entry) {
        try {
            operationLogMapper.insert(entry);
        } catch (Exception e) {
            // 日志写入失败绝不能影响正常业务请求
            log.warn("操作日志写入失败：{}", e.getMessage());
        }
    }

    @Override
    public Page<OperationLog> page(String operatorId, int pageNum, int pageSize,
                                   String userId, String action, String result,
                                   String startDate, String endDate) {
        requireAdmin(operatorId);
        int current = Math.max(pageNum, 1);
        int size = Math.min(Math.max(pageSize, 1), 200);

        LambdaQueryWrapper<OperationLog> qw = new LambdaQueryWrapper<>();
        if (!isBlank(userId)) {
            qw.and(w -> w.like(OperationLog::getUserId, userId)
                    .or().like(OperationLog::getUserName, userId));
        }
        if (!isBlank(action)) {
            qw.eq(OperationLog::getAction, action);
        }
        if (!isBlank(result)) {
            qw.eq(OperationLog::getResult, result);
        }
        try {
            if (!isBlank(startDate)) {
                qw.ge(OperationLog::getCreateTime, LocalDate.parse(startDate).atStartOfDay());
            }
            if (!isBlank(endDate)) {
                qw.lt(OperationLog::getCreateTime, LocalDate.parse(endDate).plusDays(1).atStartOfDay());
            }
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
        qw.orderByDesc(OperationLog::getCreateTime).orderByDesc(OperationLog::getId);
        return operationLogMapper.selectPage(new Page<>(current, size), qw);
    }

    @Override
    public List<String> actions(String operatorId) {
        requireAdmin(operatorId);
        List<Object> values = operationLogMapper.selectObjs(
                new QueryWrapper<OperationLog>().select("DISTINCT action").orderByAsc("action"));
        return values.stream().filter(Objects::nonNull).map(Object::toString).collect(Collectors.toList());
    }

    /** 仅校级管理员可查看操作日志 */
    private void requireAdmin(String operatorId) {
        if (isBlank(operatorId)) {
            throw new IllegalArgumentException("缺少操作人信息，请重新登录后再操作");
        }
        User operator = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUserId, operatorId));
        if (operator == null || !"admin".equals(operator.getRole())) {
            throw new ForbiddenException("仅校级管理员可查看操作日志");
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
