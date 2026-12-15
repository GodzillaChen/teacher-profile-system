// @author skye17
// 课时汇总实现：
//   查询：12 个月补 0，年度累计与预警（专任 200 / 兼课 60）
//   导入：解析 Excel（工号 + 1~12 月），按 工号+年+月 覆盖写入
// 权限：校级导入全校；部门管理者仅限本部门教师；教师不可导入
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.common.ForbiddenException;

import cn.skye17.teacherphoto.dto.MonthlyHoursDTO;
import cn.skye17.teacherphoto.entity.MonthlyHours;
import cn.skye17.teacherphoto.entity.Teacher;
import cn.skye17.teacherphoto.entity.User;
import cn.skye17.teacherphoto.mapper.MonthlyHoursMapper;
import cn.skye17.teacherphoto.mapper.TeacherMapper;
import cn.skye17.teacherphoto.mapper.UserMapper;
import cn.skye17.teacherphoto.service.MonthlyHoursService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MonthlyHoursServiceImpl implements MonthlyHoursService {

    private final MonthlyHoursMapper monthlyHoursMapper;
    private final TeacherMapper teacherMapper;
    private final UserMapper userMapper;

    /** 专任教师年度课时预警阈值 */
    private static final BigDecimal FULL_TIME_THRESHOLD = BigDecimal.valueOf(200);
    /** 兼课教师年度课时预警阈值 */
    private static final BigDecimal PART_TIME_THRESHOLD = BigDecimal.valueOf(60);

    @Override
    public MonthlyHoursDTO getByEmpNo(String empNo, Integer year) {
        if (empNo == null || empNo.isBlank()) {
            throw new IllegalArgumentException("工号不能为空");
        }
        int y = year == null || year <= 0 ? LocalDate.now().getYear() : year;
        Teacher teacher = teacherMapper.selectOne(
                new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, empNo.trim()));

        BigDecimal threshold = isPartTime(teacher) ? PART_TIME_THRESHOLD : FULL_TIME_THRESHOLD;

        // 查出有记录的月份，再补齐 1~12 月
        List<MonthlyHours> rows = monthlyHoursMapper.selectList(new LambdaQueryWrapper<MonthlyHours>()
                .eq(MonthlyHours::getEmpNo, empNo.trim())
                .eq(MonthlyHours::getYear, y));
        Map<Integer, BigDecimal> byMonth = new HashMap<>();
        for (MonthlyHours r : rows) {
            byMonth.put(r.getMonth(), r.getHours());
        }
        List<MonthlyHoursDTO.MonthItem> months = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int m = 1; m <= 12; m++) {
            BigDecimal h = byMonth.getOrDefault(m, BigDecimal.ZERO);
            months.add(new MonthlyHoursDTO.MonthItem(m, h));
            total = total.add(h);
        }

        MonthlyHoursDTO dto = new MonthlyHoursDTO();
        dto.setEmpNo(empNo.trim());
        dto.setTeacherName(teacher == null ? null : teacher.getName());
        dto.setPostCategory(teacher == null ? null : teacher.getPostCategory());
        dto.setYear(y);
        dto.setThreshold(threshold);
        dto.setMonths(months);
        dto.setTotal(total);
        dto.setMonthAvg(total.divide(BigDecimal.valueOf(12), 1, RoundingMode.HALF_UP));
        boolean warning = total.compareTo(threshold) < 0;
        dto.setWarning(warning);
        dto.setWarningText(warning
                ? "截至当前，年度累计课时 " + plain(total) + " 课时，低于"
                  + (isPartTime(teacher) ? "兼课教师" : "专任教师") + "预警线 " + plain(threshold) + " 课时"
                : "年度累计课时 " + plain(total) + " 课时，已达到"
                  + (isPartTime(teacher) ? "兼课教师" : "专任教师") + "预警线 " + plain(threshold) + " 课时");
        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importExcel(MultipartFile file, String operatorId, Integer year) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要导入的 Excel 文件");
        }
        String name = file.getOriginalFilename();
        if (name == null || !(name.toLowerCase().endsWith(".xlsx") || name.toLowerCase().endsWith(".xls"))) {
            throw new IllegalArgumentException("仅支持 Excel 文件（.xlsx/.xls）");
        }
        // 权限：仅校级 / 部门管理者可导入
        User operator = operatorId == null || operatorId.isBlank() ? null
                : userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUserId, operatorId.trim()));
        if (operator == null || (!"admin".equals(operator.getRole()) && !"dept".equals(operator.getRole()))) {
            throw new ForbiddenException("仅校级或部门管理者可导入课时");
        }
        int y = year == null || year <= 0 ? LocalDate.now().getYear() : year;

        int rows = 0;
        int teachers = 0;
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            Map<String, Boolean> seen = new LinkedHashMap<>();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                String empNo = fmt.formatCellValue(row.getCell(0)).trim();
                if (empNo.isEmpty()) continue;
                Teacher teacher = teacherMapper.selectOne(
                        new LambdaQueryWrapper<Teacher>().eq(Teacher::getEmpNo, empNo));
                if (teacher == null) {
                    throw new IllegalArgumentException("第 " + (i + 1) + " 行工号不存在：" + empNo);
                }
                if ("dept".equals(operator.getRole())
                        && !Objects.equals(teacher.getDept(), operator.getDept())) {
                    throw new IllegalArgumentException("第 " + (i + 1) + " 行 " + empNo + " 不属于本部门，无法导入");
                }
                for (int m = 1; m <= 12; m++) {
                    BigDecimal hours = parseHours(fmt.formatCellValue(row.getCell(m)));
                    if (hours == null) continue; // 空单元格跳过，不覆盖已有数据
                    upsert(empNo, y, m, hours);
                    rows++;
                }
                seen.put(empNo, true);
                teachers = seen.size();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("读取 Excel 失败，请确认文件格式正确");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("year", y);
        result.put("teacherCount", teachers);
        result.put("cellCount", rows);
        return result;
    }

    @Override
    public byte[] buildTemplate() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("每月课时");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("工号");
            for (int m = 1; m <= 12; m++) {
                header.createCell(m).setCellValue(m + "月");
            }
            // 示例行：仅作填写格式参考，导入时可删除
            Row sample = sheet.createRow(1);
            sample.createCell(0).setCellValue("T001");
            for (int m = 1; m <= 12; m++) {
                sample.createCell(m).setCellValue(18.5);
            }
            for (int c = 0; c <= 12; c++) {
                sheet.setColumnWidth(c, 12 * 256);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("生成模板失败");
        }
    }

    /** 按 工号+年+月 更新或插入 */
    private void upsert(String empNo, int year, int month, BigDecimal hours) {
        MonthlyHours old = monthlyHoursMapper.selectOne(new LambdaQueryWrapper<MonthlyHours>()
                .eq(MonthlyHours::getEmpNo, empNo)
                .eq(MonthlyHours::getYear, year)
                .eq(MonthlyHours::getMonth, month));
        if (old == null) {
            MonthlyHours entity = new MonthlyHours();
            entity.setEmpNo(empNo);
            entity.setYear(year);
            entity.setMonth(month);
            entity.setHours(hours);
            monthlyHoursMapper.insert(entity);
        } else {
            old.setHours(hours);
            monthlyHoursMapper.updateById(old);
        }
    }

    /** 解析课时单元格：空返回 null；非法值直接报错，避免静默写错数据 */
    private BigDecimal parseHours(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            BigDecimal v = new BigDecimal(raw.trim());
            if (v.compareTo(BigDecimal.ZERO) < 0) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("课时格式不正确：" + raw);
        }
    }

    private boolean isPartTime(Teacher teacher) {
        return teacher != null && teacher.getPostCategory() != null
                && teacher.getPostCategory().contains("兼课");
    }

    private String plain(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }
}
