// @author skye17
// 计划任务业务层实现：按工号查询 + 教师自助增删改
// 写操作统一 @CacheEvict 清空 planTask 缓存，保证下次查询立刻看到最新清单
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.entity.PlanTask;
import cn.skye17.teacherphoto.mapper.PlanTaskMapper;
import cn.skye17.teacherphoto.service.PlanTaskService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PlanTaskServiceImpl implements PlanTaskService {

    private final PlanTaskMapper planTaskMapper;

    /** 任务状态允许的三种取值（与前端下拉框一致） */
    private static final Set<String> VALID_STATUS = Set.of("未开始", "进行中", "已完成");

    @Override
    @Cacheable(cacheNames = "planTask", key = "'emp:' + #empNo", sync = true)
    public List<PlanTask> listByEmpNo(String empNo) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        return planTaskMapper.selectList(new LambdaQueryWrapper<PlanTask>()
                .eq(PlanTask::getEmpNo, empNo.trim())
                .orderByAsc(PlanTask::getDeadline));
    }

    @Override
    @CacheEvict(cacheNames = {"planTask", "score", "deptStats"}, allEntries = true)
    public void addTask(PlanTask task) {
        // 1. 必填校验：工号 / 名称 / 计划完成时间 / 状态
        if (task == null || isBlank(task.getEmpNo()) || isBlank(task.getTitle())
                || task.getDeadline() == null || isBlank(task.getStatus())) {
            throw new IllegalArgumentException("工号、任务名称、计划完成时间、状态均为必填项");
        }
        // 2. 状态合法性校验
        checkStatus(task.getStatus());
        // 3. 防御：主键由数据库自增分配
        task.setId(null);
        planTaskMapper.insert(task);
    }

    @Override
    @CacheEvict(cacheNames = {"planTask", "score", "deptStats"}, allEntries = true)
    public void updateTask(Long id, PlanTask task) {
        if (task == null || isBlank(task.getTitle()) || task.getDeadline() == null || isBlank(task.getStatus())) {
            throw new IllegalArgumentException("任务名称、计划完成时间、状态均为必填项");
        }
        checkStatus(task.getStatus());
        // 1. 任务必须存在
        PlanTask old = planTaskMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("任务不存在，可能已被删除");
        }
        // 2. 教师只能改自己的任务（empNo 与任务原属教师不一致时拒绝）
        if (!Objects.equals(old.getEmpNo(), task.getEmpNo())) {
            throw new ForbiddenException("只能修改自己的计划任务");
        }
        // 3. 只更新三个可编辑字段，其余保持不变
        old.setTitle(task.getTitle().trim());
        old.setDeadline(task.getDeadline());
        old.setStatus(task.getStatus());
        planTaskMapper.updateById(old);
    }

    @Override
    @CacheEvict(cacheNames = {"planTask", "score", "deptStats"}, allEntries = true)
    public void deleteTask(Long id, String empNo) {
        PlanTask old = planTaskMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("任务不存在，可能已被删除");
        }
        // 教师只能删自己的任务
        if (!Objects.equals(old.getEmpNo(), empNo)) {
            throw new ForbiddenException("只能删除自己的计划任务");
        }
        planTaskMapper.deleteById(id);
    }

    /** 状态必须是 未开始/进行中/已完成 之一 */
    private void checkStatus(String status) {
        if (!VALID_STATUS.contains(status)) {
            throw new IllegalArgumentException("状态必须是 未开始/进行中/已完成 之一");
        }
    }

    /** 字符串判空 */
    private boolean isBlank(String s) {
        return Objects.isNull(s) || s.isBlank();
    }
}
