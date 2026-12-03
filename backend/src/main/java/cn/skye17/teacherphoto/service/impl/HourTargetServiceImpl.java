// @author skye17
// 年度学时目标业务实现：
//   读取按登录人权限校验（本人 / 本部门 / 全校），写操作仅校级与本部门管理者；
//   目标变化会影响画像页完成率与四维评分，因此写操作统一清理 training / score / deptStats 缓存
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.entity.HourTarget;
import cn.skye17.teacherphoto.mapper.HourTargetMapper;
import cn.skye17.teacherphoto.service.HourTargetService;
import cn.skye17.teacherphoto.support.AccessGuard;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class HourTargetServiceImpl implements HourTargetService {

    private final HourTargetMapper hourTargetMapper;
    private final AccessGuard accessGuard;

    /** 分类取值与 t_training.category 保持一致 */
    private static final Set<String> VALID_CATEGORIES = Set.of("师德师风", "教学能力", "企业实践", "教研科研", "其他");

    @Override
    public List<HourTarget> listByEmpNo(String empNo, Integer year) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        accessGuard.assertCanViewTeacher(empNo.trim());
        LambdaQueryWrapper<HourTarget> query = new LambdaQueryWrapper<HourTarget>()
                .eq(HourTarget::getEmpNo, empNo.trim());
        if (year != null && year > 0) {
            query.eq(HourTarget::getYear, year);
        }
        query.orderByDesc(HourTarget::getYear).orderByAsc(HourTarget::getId);
        return hourTargetMapper.selectList(query);
    }

    @Override
    @CacheEvict(cacheNames = {"training", "score", "deptStats"}, allEntries = true)
    public void add(HourTarget target) {
        if (target == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        accessGuard.assertCanManageTeacher(target.getEmpNo());
        validate(target);
        Long count = hourTargetMapper.selectCount(new LambdaQueryWrapper<HourTarget>()
                .eq(HourTarget::getEmpNo, target.getEmpNo().trim())
                .eq(HourTarget::getYear, target.getYear())
                .eq(HourTarget::getCategory, target.getCategory()));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("该教师 " + target.getYear() + " 年的「"
                    + target.getCategory() + "」目标已存在，请直接编辑");
        }
        target.setId(null);
        target.setEmpNo(target.getEmpNo().trim());
        hourTargetMapper.insert(target);
    }

    @Override
    @CacheEvict(cacheNames = {"training", "score", "deptStats"}, allEntries = true)
    public void update(Long id, HourTarget target) {
        if (target == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        HourTarget old = hourTargetMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("学时目标不存在，可能已被删除");
        }
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        validate(target);
        // 工号不可改：目标始终归属原教师
        Long count = hourTargetMapper.selectCount(new LambdaQueryWrapper<HourTarget>()
                .eq(HourTarget::getEmpNo, old.getEmpNo())
                .eq(HourTarget::getYear, target.getYear())
                .eq(HourTarget::getCategory, target.getCategory())
                .ne(HourTarget::getId, id));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("该教师 " + target.getYear() + " 年的「"
                    + target.getCategory() + "」目标已存在");
        }
        old.setYear(target.getYear());
        old.setCategory(target.getCategory());
        old.setTargetHours(target.getTargetHours());
        hourTargetMapper.updateById(old);
    }

    @Override
    @CacheEvict(cacheNames = {"training", "score", "deptStats"}, allEntries = true)
    public void delete(Long id) {
        HourTarget old = hourTargetMapper.selectById(id);
        if (old == null) {
            throw new IllegalArgumentException("学时目标不存在，可能已被删除");
        }
        accessGuard.assertCanManageTeacher(old.getEmpNo());
        hourTargetMapper.deleteById(id);
    }

    /** 必填与取值校验 */
    private void validate(HourTarget target) {
        if (target.getEmpNo() == null || target.getEmpNo().isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        accessGuard.requireTeacher(target.getEmpNo());
        if (target.getYear() == null || target.getYear() < 2000 || target.getYear() > 2100) {
            throw new IllegalArgumentException("年度必须在 2000~2100 之间");
        }
        if (target.getCategory() == null || !VALID_CATEGORIES.contains(target.getCategory())) {
            throw new IllegalArgumentException("分类必须是：师德师风/教学能力/企业实践/教研科研/其他");
        }
        if (target.getTargetHours() == null
                || target.getTargetHours().compareTo(BigDecimal.ZERO) < 0
                || target.getTargetHours().compareTo(BigDecimal.valueOf(999)) > 0) {
            throw new IllegalArgumentException("目标学时必须在 0~999 之间");
        }
    }
}
