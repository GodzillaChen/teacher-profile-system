// @author skye17
// 业务层接口：定义"教师信息管理"的两个核心能力——新增教师、分页查询教师
// Controller 只负责接收/返回参数，具体业务规则和数据库操作都收敛在 Service 层，
// 这样以后换前端（小程序/APP）或加缓存时，业务代码可以原样复用
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.Teacher;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface TeacherService {

    /**
     * 新增教师（仅校级管理员）
     * @param teacher    前端提交的教师信息
     * @param operatorId 操作人登录工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级、工号或姓名为空、工号已存在时抛出
     */
    void addTeacher(Teacher teacher, String operatorId);

    /**
     * 分页 + 条件查询教师列表
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword  关键词，模糊匹配姓名或工号，可为空
     * @param dept     所属部门精确筛选，可为空
     * @param title    职称精确筛选，可为空
     * @param education 最高学历精确筛选，可为空
     * @return 分页结果（records 数据 + total 总条数 + pages 总页数）
     */
    IPage<Teacher> pageQuery(int pageNum, int pageSize, String keyword, String dept, String title, String education);

    /**
     * 编辑教师（按 id 整体更新）
     * 权限约定：校级可改任意教师；部门管理者只能改本部门教师；
     *          教师本人只能改自己的档案，且岗位大类 / 教师类型保持库中原值不变
     * @param id         要修改的教师主键
     * @param teacher    前端提交的新数据
     * @param operatorId 操作人登录工号（对应 t_user.user_id），用于角色校验
     * @throws IllegalArgumentException 教师不存在、必填项为空、工号被他人占用、越权修改时抛出
     */
    void updateTeacher(Long id, Teacher teacher, String operatorId);

    /**
     * 删除教师（仅校级管理员）
     * @param id         要删除的教师主键
     * @param operatorId 操作人登录工号（后端校验必须是 admin）
     * @throws IllegalArgumentException 操作人非校级、教师不存在时抛出
     */
    void deleteTeacher(Long id, String operatorId);

    /**
     * 按工号查询教师完整档案（"基本信息"页用：登录账号通过 emp_no 关联到教师档案）
     * @param empNo 教师工号（t_teacher.emp_no，唯一）
     * @return 教师完整信息
     * @throws IllegalArgumentException 工号对应的教师不存在时抛出
     */
    Teacher getByEmpNo(String empNo);

    /**
     * Excel 批量导入教师（仅校级管理员）
     * @param file       .xlsx 文件（22 列，列顺序见 buildImportTemplate）
     * @param operatorId 操作人登录工号
     * @return { successCount, skipCount, errorCount, skipped[], errors[] }
     */
    Map<String, Object> importTeachers(MultipartFile file, String operatorId);

    /** 生成教师导入模板（.xlsx） */
    byte[] buildImportTemplate();

    /**
     * 按工号集合批量查询教师（画像弹窗批量查看时用）。
     * 不校验权限——Controller 层负责调用 AccessGuard 过滤越权工号。
     * @param empNos 工号集合，不可为空
     * @return 匹配的教师列表（顺序与 empNos 中的命中顺序可能不同，按 id 升序返回）
     */
    List<Teacher> listByEmpNos(List<String> empNos);
}
