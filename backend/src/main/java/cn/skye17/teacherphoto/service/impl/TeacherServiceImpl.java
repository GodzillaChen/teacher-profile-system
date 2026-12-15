// @author skye17
// 业务层实现：新增教师 + 分页查询教师
// 关于"中间层"的说明：这里的 Controller -> Service -> Mapper 就是标准三层架构，
// 其中 Service 这一层在并发场景下的价值是——把"校验 + 防重 + 落库"收敛成一个事务边界，
// 配合数据库唯一约束，1000 人同时提交同一工号也只有 1 条能成功，其余返回友好提示
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.TeacherService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service // 注册为 Spring Bean，Controller 通过构造器注入使用
@RequiredArgsConstructor // Lombok：为所有 final 字段生成构造器（替代 @Autowired 注入）
public class TeacherServiceImpl implements TeacherService {

    private final TeacherMapper teacherMapper;
    private final UserMapper userMapper;

    /**
     * 导入模板列顺序：与前端 ImportModal 的说明、Excel 模板保持严格一致。
     * 改动列顺序时必须同步修改 parseRow 的下标，否则会把数据写错字段。
     */
    private static final String[] TEMPLATE_HEADERS = {
            "工号", "姓名", "性别", "年龄", "民族", "政治面貌", "电话", "入职时间", "离职时间",
            "教龄", "职称", "部门", "职工属性", "岗位大类", "教师类型", "教师资格证类型",
            "职业资格证书", "最高学历", "学位", "学习性质", "毕业学校", "专业"
    };

    /**
     * 新增教师（防重策略：先查后插做友好提示 + 数据库唯一索引做最终兜底）
     * 为什么不只用"先查后插"？1000 并发下两个请求可能同时通过检查（都查到"不存在"），
     * 然后同时插入——唯一索引能让第二个插入直接失败，这是并发安全的最后一道防线
     */
    /** 新增教师：影响部门/全校人数与平均分统计，同步清理看板与评分缓存 */
    @Override
    @CacheEvict(cacheNames = {"teacher", "score", "deptStats"}, allEntries = true)
    public void addTeacher(Teacher teacher, String operatorId) {
        // 0. 权限：仅校级管理员可新增教师
        requireAdmin(operatorId);
        // 1. 基础校验：必填字段（工号、姓名）
        if (isBlank(teacher.getEmpNo()) || isBlank(teacher.getName())) {
            throw new IllegalArgumentException("工号和姓名为必填项");
        }

        // 2. 友好查重：正常情况下提前拦截，提示更友好
        Long count = teacherMapper.selectCount(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, teacher.getEmpNo()));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("工号 " + teacher.getEmpNo() + " 已存在，请勿重复添加");
        }

        // 3. 防御：主键必须由数据库自增分配，强制清空客户端传来的 id。
        //    否则前端表单残留旧 id 时（如查看/编辑后再新增），会按旧 id 插入触发主键冲突，
        //    DuplicateKeyException 被下方统一翻译成"工号已存在"，产生误导性报错
        teacher.setId(null);

        // 4. 落库；若极端并发下撞了唯一索引，转为可读的错误信息
        try {
            teacherMapper.insert(teacher);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("工号 " + teacher.getEmpNo() + " 已存在，请勿重复添加");
        }
    }

    /**
     * 分页查询：keyword 模糊匹配姓名/工号，dept/title/education 精确筛选
     * 性能要点：t_teacher 表在 name、dept 上建了索引，emp_no 是唯一索引，
     * 千级数据量的模糊查询也在毫秒级；并发再涨时优先考虑覆盖索引，而不是加缓存
     */
    @Override
    public IPage<Teacher> pageQuery(int pageNum, int pageSize, String keyword, String dept, String title, String education) {
        // 防御：页码/条数做上限约束，避免恶意请求 pageSize=100万 拖垮数据库
        int size = Math.min(Math.max(pageSize, 1), 100);
        int num = Math.max(pageNum, 1);

        // 构造查询条件（Lambda 引用实体字段，编译期就能检查列名写没写错）
        LambdaQueryWrapper<Teacher> wrapper = new LambdaQueryWrapper<>();
        if (!isBlank(keyword)) {
            // like 拼接成 (name LIKE ? OR emp_no LIKE ?)，参数预编译，无 SQL 注入风险
            wrapper.and(w -> w.like(Teacher::getName, keyword)
                              .or().like(Teacher::getEmpNo, keyword));
        }
        if (!isBlank(dept)) {
            wrapper.eq(Teacher::getDept, dept);
        }
        if (!isBlank(title)) {
            wrapper.eq(Teacher::getTitle, title);
        }
        if (!isBlank(education)) {
            wrapper.eq(Teacher::getEducation, education);
        }
        // 排序：新录入的排前面
        wrapper.orderByDesc(Teacher::getId);

        // page() 会自动追加 LIMIT 并额外执行一条 COUNT 统计总数
        return teacherMapper.selectPage(new Page<>(num, size), wrapper);
    }

    /**
     * 编辑教师：先确认存在，再校验工号唯一（排除自己这条），最后整体更新
     * 说明：updateById 默认"非空才更新"——表单里没填的字段不会被清空，
     * 教学阶段这样最省心；如需"传 null 就清空该列"，要配合字段策略配置，先不做
     *
     * @CacheEvict(allEntries = true)：写操作必须让旧缓存失效，否则页面会继续显示改之前的数据。
     * 这里清整个 teacher 缓存而不是单个 key，是因为编辑可能改了工号，
     * 按新工号算的 key 找不到旧记录，全清最稳（教师档案总量小，清空代价可以忽略）
     */
    @Override
    @CacheEvict(cacheNames = {"teacher", "score", "deptStats"}, allEntries = true)
    public void updateTeacher(Long id, Teacher teacher, String operatorId) {
        // 1. 确认目标存在（并发下可能刚被别人删除）
        Teacher db = teacherMapper.selectById(id);
        if (db == null) {
            throw new IllegalArgumentException("教师不存在或已被删除");
        }
        // 1.1 权限校验：校级可改任意教师；部门管理者只能改本部门；教师只能改本人
        //     教师本人在提交时强制还原岗位大类 / 教师类型，避免绕过前端直接调接口修改
        User operator = requireOperator(operatorId);
        String role = operator.getRole();
        if ("dept".equals(role)) {
            if (!Objects.equals(db.getDept(), operator.getDept())) {
                throw new ForbiddenException("只能修改本部门教师的信息");
            }
        } else if (!"admin".equals(role)) {
            if (!Objects.equals(operator.getEmpNo(), db.getEmpNo())) {
                throw new ForbiddenException("只能修改本人的信息");
            }
            teacher.setPostCategory(db.getPostCategory());
            teacher.setTeacherType(db.getTeacherType());
        }
        // 2. 必填校验
        if (isBlank(teacher.getEmpNo()) || isBlank(teacher.getName())) {
            throw new IllegalArgumentException("工号和姓名为必填项");
        }
        // 3. 工号唯一校验：条件里用 ne(id) 排除自己，避免"改了自己却提示工号重复"
        Long count = teacherMapper.selectCount(
                new LambdaQueryWrapper<Teacher>()
                        .eq(Teacher::getEmpNo, teacher.getEmpNo())
                        .ne(Teacher::getId, id));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("工号 " + teacher.getEmpNo() + " 已被其他教师使用");
        }
        // 4. 落库：按 id 更新（实体里带 id，updateById 会跳过 null 字段）
        teacher.setId(id);
        try {
            teacherMapper.updateById(teacher);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("工号 " + teacher.getEmpNo() + " 已被其他教师使用");
        }
    }

    /** 删除教师：仅校级管理员；同时清掉教师/评分/看板缓存 */
    @Override
    @CacheEvict(cacheNames = {"teacher", "score", "deptStats"}, allEntries = true)
    public void deleteTeacher(Long id, String operatorId) {
        requireAdmin(operatorId);
        if (teacherMapper.deleteById(id) == 0) {
            throw new IllegalArgumentException("教师不存在或已被删除");
        }
    }

    /**
     * 按工号查教师档案：emp_no 有唯一索引，最多命中一条；查不到说明账号未关联有效档案
     * 画像页每次打开都会调用，因此加缓存（缓存名 teacher，10 分钟过期）
     * sync = true：缓存未命中时同一 key 只放一个线程回源，其余等待，避免并发瞬间全部打到数据库（缓存击穿）
     */
    @Override
    @Cacheable(cacheNames = "teacher", key = "'emp:' + #empNo", sync = true)
    public Teacher getByEmpNo(String empNo) {
        if (isBlank(empNo)) {
            throw new IllegalArgumentException("当前账号未关联教师档案");
        }
        Teacher teacher = teacherMapper.selectOne(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, empNo));
        if (teacher == null) {
            throw new IllegalArgumentException("未找到工号为 " + empNo + " 的教师档案");
        }
        return teacher;
    }

    @Override
    @CacheEvict(cacheNames = {"teacher", "score", "deptStats"}, allEntries = true)
    public Map<String, Object> importTeachers(MultipartFile file, String operatorId) {
        // 仅校级可导入：批量写教师档案影响面大，下放给部门端风险高
        requireAdmin(operatorId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要导入的 Excel 文件");
        }
        String name = file.getOriginalFilename();
        if (name == null || !(name.toLowerCase().endsWith(".xlsx") || name.toLowerCase().endsWith(".xls"))) {
            throw new IllegalArgumentException("仅支持 Excel 文件（.xlsx/.xls）");
        }

        int successCount = 0;
        List<Map<String, Object>> skipped = new ArrayList<>();
        List<Map<String, Object>> errors = new ArrayList<>();
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlankRow(row, fmt)) continue;
                int rowNo = i + 1;
                try {
                    Teacher teacher = parseRow(row, fmt);
                    if (isBlank(teacher.getEmpNo()) || isBlank(teacher.getName())) {
                        throw new IllegalArgumentException("工号和姓名为必填项");
                    }
                    Long exists = teacherMapper.selectCount(new LambdaQueryWrapper<Teacher>()
                            .eq(Teacher::getEmpNo, teacher.getEmpNo()));
                    if (exists != null && exists > 0) {
                        skipped.add(rowMessage(rowNo, teacher.getEmpNo(), "工号已存在，已跳过"));
                        continue;
                    }
                    // 主键交给数据库自增，防止模板里残留 id 造成覆盖
                    teacher.setId(null);
                    teacherMapper.insert(teacher);
                    successCount++;
                } catch (DuplicateKeyException e) {
                    skipped.add(rowMessage(rowNo, null, "工号已存在，已跳过"));
                } catch (IllegalArgumentException e) {
                    errors.add(rowMessage(rowNo, null, e.getMessage()));
                } catch (Exception e) {
                    errors.add(rowMessage(rowNo, null, "数据格式不正确，请检查该行"));
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("读取 Excel 失败，请确认文件格式正确");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("successCount", successCount);
        result.put("skipCount", skipped.size());
        result.put("errorCount", errors.size());
        result.put("skipped", skipped);
        result.put("errors", errors);
        return result;
    }

    @Override
    public byte[] buildImportTemplate() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("教师信息");
            Row header = sheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
                header.createCell(i).setCellValue(TEMPLATE_HEADERS[i]);
                sheet.setColumnWidth(i, 16 * 256);
            }
            // 示例行：仅作格式参考，导入时会作为一条真实数据，请删除或替换后再导入
            Row sample = sheet.createRow(1);
            String[] values = {
                    "T100", "张老师", "男", "28", "汉族", "群众", "13800000000", "2025-09-01", "",
                    "2", "讲师", "智能控制与应用", "在职", "专任教师", "专业教师", "高等学校",
                    "无", "本科", "学士", "全日制", "示例大学", "示例专业"
            };
            for (int i = 0; i < values.length; i++) {
                sample.createCell(i).setCellValue(values[i]);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("生成导入模板失败");
        }
    }

    @Override
    public List<Teacher> listByEmpNos(List<String> empNos) {
        if (empNos == null || empNos.isEmpty()) {
            return List.of();
        }
        return teacherMapper.selectList(
                new LambdaQueryWrapper<Teacher>()
                        .in(Teacher::getEmpNo, empNos)
                        .orderByAsc(Teacher::getId));
    }

    /** 把 Excel 一行解析成教师实体（列顺序与 TEMPLATE_HEADERS 一致） */
    private Teacher parseRow(Row row, DataFormatter fmt) {
        Teacher t = new Teacher();
        t.setEmpNo(str(row, 0, fmt));
        t.setName(str(row, 1, fmt));
        t.setGender(str(row, 2, fmt));
        t.setAge(integer(row, 3, fmt));
        t.setEthnicity(str(row, 4, fmt));
        t.setPolitical(str(row, 5, fmt));
        t.setPhone(str(row, 6, fmt));
        t.setEmployDate(date(row, 7, fmt));
        t.setQuitDate(date(row, 8, fmt));
        t.setTeachYears(integer(row, 9, fmt));
        t.setTitle(str(row, 10, fmt));
        t.setDept(str(row, 11, fmt));
        t.setEmployStatus(str(row, 12, fmt));
        t.setPostCategory(str(row, 13, fmt));
        t.setTeacherType(str(row, 14, fmt));
        t.setTeachCert(str(row, 15, fmt));
        t.setJobCert(str(row, 16, fmt));
        t.setEducation(str(row, 17, fmt));
        t.setDegree(str(row, 18, fmt));
        t.setStudyType(str(row, 19, fmt));
        t.setGraduateSchool(str(row, 20, fmt));
        t.setMajor(str(row, 21, fmt));
        return t;
    }

    /** 单元格文本（去首尾空格，空串转 null） */
    private String str(Row row, int idx, DataFormatter fmt) {
        String v = fmt.formatCellValue(row.getCell(idx)).trim();
        return v.isEmpty() ? null : v;
    }

    /** 数字单元格：空返回 null，非法值报错并定位到"年龄/教龄格式不正确" */
    private Integer integer(Row row, int idx, DataFormatter fmt) {
        String v = str(row, idx, fmt);
        if (v == null) return null;
        try {
            return (int) Double.parseDouble(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("年龄/教龄必须填写数字：" + v);
        }
    }

    /** 日期单元格：兼容 Excel 日期格式与 2025-09-01 / 2025/9/1 / 20250901 三种文本写法 */
    private LocalDate date(Row row, int idx, DataFormatter fmt) {
        Cell cell = row.getCell(idx);
        if (cell == null) return null;
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }
        String v = fmt.formatCellValue(cell).trim();
        if (v.isEmpty()) return null;
        String normalized = v.replace('/', '-').replace('.', '-');
        try {
            return LocalDate.parse(normalized, DateTimeFormatter.ofPattern("yyyy-M-d"));
        } catch (Exception ignored) {
            // 继续尝试紧凑格式
        }
        try {
            return LocalDate.parse(normalized, DateTimeFormatter.BASIC_ISO_DATE);
        } catch (Exception e) {
            throw new IllegalArgumentException("日期格式应为 YYYY-MM-DD：" + v);
        }
    }

    /** 整行是否为空（跳过 Excel 末尾的空白行） */
    private boolean isBlankRow(Row row, DataFormatter fmt) {
        for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
            if (!fmt.formatCellValue(row.getCell(i)).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private Map<String, Object> rowMessage(int rowNo, String empNo, String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("row", rowNo);
        if (empNo != null) m.put("empNo", empNo);
        m.put("message", message);
        return m;
    }

    /** 字符串判空（null、空串、纯空格都算空） */
    private boolean isBlank(String s) {
        return Objects.isNull(s) || s.isBlank();
    }

    /** 校验操作人存在，返回操作人账号 */
    private User requireOperator(String operatorId) {
        if (isBlank(operatorId)) {
            throw new IllegalArgumentException("缺少操作人信息，请重新登录后再操作");
        }
        User operator = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUserId, operatorId.trim()));
        if (operator == null) {
            throw new IllegalArgumentException("操作人不存在，请重新登录");
        }
        return operator;
    }

    /** 校验操作人是校级管理员 */
    private void requireAdmin(String operatorId) {
        User operator = requireOperator(operatorId);
        if (!"admin".equals(operator.getRole())) {
            throw new ForbiddenException("仅校级管理员可执行该操作");
        }
    }
}
