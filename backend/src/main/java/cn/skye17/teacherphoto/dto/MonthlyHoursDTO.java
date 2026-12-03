// @author skye17
// 课时汇总返回结构：教师信息 + 12 个月课时 + 年度累计 + 预警
package cn.skye17.teacherphoto.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class MonthlyHoursDTO {

    private String empNo;
    private String teacherName;
    /** 岗位大类：专任教师 / 兼课教师 */
    private String postCategory;
    private Integer year;
    /** 预警阈值：专任 200 / 兼课 60 */
    private BigDecimal threshold;
    /** 12 个月明细（无记录的月份补 0） */
    private List<MonthItem> months;
    /** 年度累计课时 */
    private BigDecimal total;
    /** 月均课时（按有数据的月份或 12 个月平均） */
    private BigDecimal monthAvg;
    /** 是否触发预警（年度累计 < 阈值） */
    private Boolean warning;
    private String warningText;

    @Data
    public static class MonthItem {
        private Integer month;
        private BigDecimal hours;

        public MonthItem() {
        }

        public MonthItem(Integer month, BigDecimal hours) {
            this.month = month;
            this.hours = hours;
        }
    }
}
