// @author skye17
// 接口层：课时汇总（每月课时查询 + Excel 批量导入 + 模板下载）
//   GET  /api/monthly-hours/emp-no/{empNo}?year=2026
//   POST /api/monthly-hours/import?year=2026                （multipart file，操作人取自登录态）
//   GET  /api/monthly-hours/template                        下载导入模板
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.dto.MonthlyHoursDTO;
import cn.skye17.teacherphoto.service.MonthlyHoursService;
import cn.skye17.teacherphoto.support.permission.Permission;
import cn.skye17.teacherphoto.support.permission.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/monthly-hours")
@RequiredArgsConstructor
public class MonthlyHoursController {

    private final MonthlyHoursService monthlyHoursService;
    private final PermissionGuard permissionGuard;

    /** 查询某教师某年度的每月课时与预警 */
    @GetMapping("/emp-no/{empNo}")
    public Result<MonthlyHoursDTO> getByEmpNo(@PathVariable String empNo,
                                              @RequestParam(required = false) Integer year) {
        permissionGuard.assertTeacher(Permission.DASHBOARD_READ, empNo);
        return Result.ok(monthlyHoursService.getByEmpNo(empNo, year));
    }

    /** Excel 导入每月课时（校级/部门管理者；操作人取自登录态） */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, Object>> importExcel(@RequestPart(value = "file", required = false) MultipartFile file,
                                                   @RequestParam(required = false) Integer year) {
        return Result.ok(monthlyHoursService.importExcel(file, AuthContext.getUserId(), year));
    }

    /** 下载导入模板（仅校级/部门管理者：模板只服务于导入功能） */
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        permissionGuard.require(Permission.DASHBOARD_WRITE);
        byte[] bytes = monthlyHoursService.buildTemplate();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''%E6%AF%8F%E6%9C%88%E8%AF%BE%E6%97%B6%E5%AF%BC%E5%85%A5%E6%A8%A1%E6%9D%BF.xlsx")
                .body(bytes);
    }
}
