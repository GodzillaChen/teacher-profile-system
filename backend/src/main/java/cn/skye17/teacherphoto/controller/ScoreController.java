// @author skye17
// 接口层：教师能力评分
//   GET    /api/scores/emp-no/T001?period=2025-2026-2  查询某位教师的各维度得分
//   POST   /api/scores/manual                           手工评分（校级 / 本部门管理者）
//   PUT    /api/scores/manual/{id}                      修改手工评分
//   DELETE /api/scores/manual/{id}                      删除手工评分（回到规则计算）
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.Score;
import cn.skye17.teacherphoto.service.ScoreService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/scores")
@RequiredArgsConstructor
public class ScoreController {

    private final ScoreService scoreService;
    private final PermissionGuard permissionGuard;

    /**
     * 查询教师的各维度评分
     * 示例：GET /api/scores/emp-no/T001?period=2025-2026-2
     */
    @GetMapping("/emp-no/{empNo}")
    public Result<List<Score>> list(@PathVariable String empNo,
                                    @RequestParam(required = false) String period) {
        permissionGuard.assertTeacher(Permission.DASHBOARD_READ, empNo);
        return Result.ok(scoreService.listByEmpNo(empNo, period));
    }

    /**
     * 保存手工评分（同维度同周期覆盖）
     * 示例请求体：{ "empNo": "T001", "dimName": "教学实绩", "score": 88, "period": "2025-2026-2" }
     */
    @PostMapping("/manual")
    public Result<Score> saveManual(@RequestBody Map<String, Object> body) {
        return Result.ok(scoreService.saveManual(
                str(body, "empNo"),
                str(body, "dimName"),
                decimal(body, "score"),
                str(body, "period")));
    }

    /** 修改手工评分：请求体 { "score": 90 } */
    @PutMapping("/manual/{id}")
    public Result<Void> updateManual(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        scoreService.updateManual(id, decimal(body, "score"));
        return Result.ok(null);
    }

    /** 删除手工评分 */
    @DeleteMapping("/manual/{id}")
    public Result<Void> deleteManual(@PathVariable Long id) {
        scoreService.deleteManual(id);
        return Result.ok(null);
    }

    private String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : String.valueOf(v);
    }

    /** 数值兼容数字与字符串两种 JSON 写法 */
    private BigDecimal decimal(Map<String, Object> body, String key) {
        Object v = body.get(key);
        if (v == null || String.valueOf(v).isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("评分格式不正确：" + v);
        }
    }
}
