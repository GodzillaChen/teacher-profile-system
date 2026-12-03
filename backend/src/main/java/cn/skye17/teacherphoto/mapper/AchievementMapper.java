// @author skye17
// 教科研成果数据访问层：基础 CRUD 由 MyBatis-Plus BaseMapper 提供
// 审核列表需要联查教师姓名/部门，自定义一条 join SQL（见 selectForManage）
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.Achievement;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface AchievementMapper extends BaseMapper<Achievement> {

    /**
     * 审核列表：join t_teacher 取教师姓名与当前部门（部门改名后仍按最新部门过滤），
     * 支持按部门/状态/大类筛选；待审核的排前面，同一状态按填报时间倒序
     */
    @Select("<script>" +
            "SELECT a.*, t.name AS teacher_name, t.dept AS dept " +
            "FROM t_achievement a LEFT JOIN t_teacher t ON a.emp_no = t.emp_no " +
            "<where>" +
            "<if test='dept != null and dept != \"\"'> AND t.dept = #{dept}</if>" +
            "<if test='status != null and status != \"\"'> AND a.status = #{status}</if>" +
            "<if test='category != null and category != \"\"'> AND a.category = #{category}</if>" +
            "</where>" +
            " ORDER BY FIELD(a.status, '待审核', '已驳回', '已审核'), a.id DESC" +
            "</script>")
    List<Achievement> selectForManage(@Param("dept") String dept,
                                      @Param("status") String status,
                                      @Param("category") String category);

    /** 批量统计成果的附件数量（返回 achievementId → cnt） */
    @Select("<script>" +
            "SELECT achievement_id AS achievementId, COUNT(*) AS cnt FROM t_achievement_file " +
            "WHERE achievement_id IN " +
            "<foreach collection='ids' item='i' open='(' separator=',' close=')'>#{i}</foreach> " +
            "GROUP BY achievement_id" +
            "</script>")
    List<Map<String, Object>> countFiles(@Param("ids") List<Long> ids);
}
