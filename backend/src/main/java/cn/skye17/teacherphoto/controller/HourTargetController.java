// @author skye17
// 接口层：年度学时目标（数据维护页「学时目标」页签）
//   GET    /api/hour-targets/emp-no/{empNo}?year=2026
//   POST   /api/hour-targets
//   PUT    /api/hour-targets/{id}
//   DELETE /api/hour-targets/{id}
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.HourTarget;
import cn.skye17.teacherphoto.service.HourTargetService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/hour-targets")
@RequiredArgsConstructor
public class HourTargetController {

    private final HourTargetService hourTargetService;

    /** 查询某教师年度学时目标（year 为空返回全部年度） */
    @GetMapping("/emp-no/{empNo}")
    public Result<List<HourTarget>> list(@PathVariable String empNo,
                                         @RequestParam(required = false) Integer year) {
        return Result.ok(hourTargetService.listByEmpNo(empNo, year));
    }

    @PostMapping
    public Result<Void> add(@RequestBody HourTarget target) {
        hourTargetService.add(target);
        return Result.ok(null);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody HourTarget target) {
        hourTargetService.update(id, target);
        return Result.ok(null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        hourTargetService.delete(id);
        return Result.ok(null);
    }
}
