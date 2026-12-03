// @author skye17
// 教师实体类：与数据库 t_teacher 表字段一一对应（驼峰自动映射下划线，
// 如 empNo -> emp_no，这是 MyBatis-Plus 的默认约定，无需写 @TableField）
package cn.skye17.teacherphoto.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data // Lombok：自动生成所有字段的 getter/setter/toString
@TableName("t_teacher") // 显式指定表名（类名 Teacher 默认会映射成 teacher 表，所以要标注）
public class Teacher {

    /** 主键，自增：新增时不用传，数据库自动分配 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 工号（业务主键，全局唯一，新增时必填） */
    private String empNo;

    /** 姓名（必填） */
    private String name;

    /** 性别 男/女 */
    private String gender;

    /** 年龄 */
    private Integer age;

    /** 民族 */
    private String ethnicity;

    /** 政治面貌 */
    private String political;

    /** 联系电话 */
    private String phone;

    /** 入职时间 */
    private LocalDate employDate;

    /** 离职时间（在职为 null） */
    private LocalDate quitDate;

    /** 从教年限 */
    private Integer teachYears;

    /** 教师序列职称：助教/讲师/副教授/教授 */
    private String title;

    /** 所属部门 */
    private String dept;

    /** 职工属性：在职/挂职/外聘/离职 */
    private String employStatus;

    /** 岗位大类：专任教师/兼课教师 */
    private String postCategory;

    /** 教师类型：公共教师/专业教师 */
    private String teacherType;

    /** 师德师风问题标记：0 无问题（五维师德师风记 100 分）/ 1 存在问题（一票否决记 0 分） */
    private Integer ethicsIssue;

    /** 师德师风问题说明（ethicsIssue=1 时填写，便于审核留痕） */
    private String ethicsRemark;

    /** 教师资格证类型 */
    private String teachCert;

    /** 职业资格证书 */
    private String jobCert;

    /** 最高学历 */
    private String education;

    /** 学位 */
    private String degree;

    /** 学习性质：全日制/非全日制 */
    private String studyType;

    /** 毕业学校 */
    private String graduateSchool;

    /** 所学专业 */
    private String major;

    /** 账号状态 1正常 0停用 */
    private Integer status;

    /** 创建时间（数据库默认值自动填充，实体里只读） */
    private LocalDateTime createTime;

    /** 更新时间（数据库 ON UPDATE 自动刷新） */
    private LocalDateTime updateTime;
}
