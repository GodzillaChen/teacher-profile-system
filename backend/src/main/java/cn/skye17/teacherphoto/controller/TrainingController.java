// @author skye17
// 接口层：教师培训画像与培训记录维护
//   GET    /api/trainings/emp-no/{empNo}          画像聚合数据（本人 / 本部门 / 全校）
//   GET    /api/trainings/emp-no/{empNo}/records  原始培训记录（数据维护页）
//   POST   /api/trainings                          新增培训记录（校级 / 本部门管理者）
//   PUT    /api/trainings/{id}                     修改培训记录
//   DELETE /api/trainings/{id}                     删除培训记录
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.dto.TrainingProfileDTO;
import cn.skye17.teacherphoto.entity.Training;
import cn.skye17.teacherphoto.service.TrainingService;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trainings")
@RequiredArgsConstructor
public class TrainingController {

    private final TrainingService trainingService;
    private final PermissionGuard permissionGuard;

    /**
     * 查询教师的培训画像数据
     * 示例：GET /api/trainings/emp-no/T001
     */
    @GetMapping("/emp-no/{empNo}")
    public Result<TrainingProfileDTO> profile(@PathVariable String empNo) {
        permissionGuard.assertTeacher(Permission.EDU_READ, empNo);
        return Result.ok(trainingService.getProfile(empNo));
    }

    /** 原始培训记录：数据维护页的表格数据源 */
    @GetMapping("/emp-no/{empNo}/records")
    public Result<List<Training>> records(@PathVariable String empNo) {
        return Result.ok(trainingService.listByEmpNo(empNo));
    }

    /** 新增培训记录：empNo 指向的教师必须在操作人的管理范围内 */
    @PostMapping
    public Result<Void> add(@RequestBody Training training) {
        trainingService.add(training);
        return Result.ok(null);
    }

    /** 修改培训记录 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Training training) {
        trainingService.update(id, training);
        return Result.ok(null);
    }

    /** 删除培训记录 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        trainingService.delete(id);
        return Result.ok(null);
    }
}
