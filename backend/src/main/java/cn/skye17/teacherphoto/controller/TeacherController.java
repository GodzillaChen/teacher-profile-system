// @author skye17
// 接口层（Controller）：只做三件事——收参数、调 Service、包统一响应
// 不写业务逻辑，这样接口层保持"薄"，业务规则改动不波及接口定义
//
// 已实现接口（教师信息管理-新增教师 / 查询教师）：
//   GET  /api/teachers?pageNum=1&pageSize=10&keyword=张&dept=航天工程系  分页查询
//   POST /api/teachers                                                 新增教师（仅校级）
//   PUT  /api/teachers/{id}                                            编辑教师（按角色分级校验）
//   DELETE /api/teachers/{id}                                          删除教师（仅校级）
//   POST   /api/teachers/import                                         Excel 批量导入（仅校级）
//   GET    /api/teachers/template                                       下载导入模板（仅校级）
// 操作人身份统一取自登录态 AuthContext，不再接收前端传入的 operatorId
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.AuthContext;
import cn.skye17.teacherphoto.common.ForbiddenException;
import cn.skye17.teacherphoto.common.PageResult;
import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.service.TeacherService;
import cn.skye17.teacherphoto.support.AccessGuard;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController // = @Controller + @ResponseBody：返回值自动转 JSON
@RequestMapping("/api/teachers") // 本控制器下所有接口的公共前缀
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherService teacherService;
    private final AccessGuard accessGuard;

    /**
     * 查询教师列表（分页 + 关键词 + 筛选）
     * 权限：仅校级 / 部门管理者；部门管理者强制只查本部门（忽略前端传的 dept）
     * 示例：GET /api/teachers?pageNum=1&pageSize=10&keyword=李雪梅&dept=航天工程系
     */
    @GetMapping
    public Result<IPage<Teacher>> list(@RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "10") int pageSize,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String dept,
                                       @RequestParam(required = false) String title,
                                       @RequestParam(required = false) String education) {
        String scopeDept = accessGuard.managerDept(dept);
        return Result.ok(teacherService.pageQuery(pageNum, pageSize, keyword, scopeDept, title, education));
    }

    /**
     * 新增教师（仅校级管理员）
     * 示例：POST /api/teachers
     */
    @PostMapping
    public Result<Void> add(@RequestBody Teacher teacher) {
        teacherService.addTeacher(teacher, AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 编辑教师：PUT /api/teachers/6 + 教师完整信息（JSON 请求体）
     * 权限校验：岗位大类 / 教师类型 仅校级（admin）与部门管理者（dept）可改
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Teacher teacher) {
        teacherService.updateTeacher(id, teacher, AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 删除教师（仅校级管理员）：DELETE /api/teachers/6
     * RESTful 约定：DELETE = 删除资源；返回 data 为 null，靠 code 判断成败
     */
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        teacherService.deleteTeacher(id, AuthContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 按工号查询教师完整档案：GET /api/teachers/emp-no/T001
     * 用途："基本信息"页——登录账号（t_user.emp_no）关联到教师档案后整页展示
     * 注意路径写在 /emp-no/ 前缀下，与上面的 /{id} 数字路径互不冲突
     */
    @GetMapping("/emp-no/{empNo}")
    public Result<Teacher> getByEmpNo(@PathVariable String empNo) {
        accessGuard.assertCanViewTeacher(empNo);
        return Result.ok(teacherService.getByEmpNo(empNo));
    }

    /**
     * Excel 批量导入教师（仅校级管理员）
     * 示例：POST /api/teachers/import（multipart file）
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, Object>> importTeachers(@RequestPart(value = "file", required = false) MultipartFile file) {
        accessGuard.assertAdmin();
        return Result.ok(teacherService.importTeachers(file, AuthContext.getUserId()));
    }

    /** 下载教师导入模板（浏览器直接打开，登录态可用 ?token= 传递） */
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        accessGuard.assertAdmin();
        byte[] bytes = teacherService.buildImportTemplate();
        String filename = URLEncoder.encode("教师信息导入模板.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .body(bytes);
    }

    /**
     * 按工号集合批量查询教师（画像弹窗批量查看时用）。
     * 权限：遍历每个工号，越权的直接过滤掉（不报错，返回能看到的那部分）。
     * 示例：GET /api/teachers/by-empnos?empNos=T001,T002,T003
     */
    @GetMapping("/by-empnos")
    public Result<List<Teacher>> listByEmpNos(@RequestParam String empNos) {
        // 逗号分隔 → List，去空去首尾空格
        List<String> parsed = Arrays.stream(empNos.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());

        // 过滤越权工号：只能看自己或本部门（admin 全放行）
        List<String> visible = parsed.stream()
                .filter(empNo -> canViewSafely(empNo))
                .collect(Collectors.toList());

        if (visible.isEmpty()) {
            return Result.success(List.of());
        }
        return Result.success(teacherService.listByEmpNos(visible));
    }

    /**
     * 服务端分页拉教师列表（给前端选择器/分页组件用，避免前端硬拉全量再本地分页）。
     * 与 GET /api/teachers 的区别：
     *   - 返回 PageResult 结构 { list, total, pageNum, pageSize, pages } 而不是 MyBatis-Plus 的 IPage
     *   - 只接受 keyword / dept 两个筛选（选择器场景够用，避免参数膨胀）
     * 权限：与 GET /api/teachers 一致——部门管理者强制本部门。
     * 示例：GET /api/teachers/page?pageNum=1&pageSize=10&keyword=张&dept=航天工程系
     */
    @GetMapping("/page")
    public Result<PageResult<Teacher>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String dept) {
        String scopeDept = accessGuard.managerDept(dept);
        IPage<Teacher> page = teacherService.pageQuery(pageNum, pageSize, keyword, scopeDept, null, null);
        return Result.success(PageResult.of(page));
    }

    /** 辅助：静默判断某个工号是否在当前登录人的可见范围内（不抛异常，越权返回 false） */
    private boolean canViewSafely(String empNo) {
        try {
            accessGuard.assertCanViewTeacher(empNo);
            return true;
        } catch (IllegalArgumentException | ForbiddenException ignored) {
            return false;
        }
    }
}
