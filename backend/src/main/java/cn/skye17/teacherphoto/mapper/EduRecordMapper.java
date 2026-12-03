// @author skye17
// 继续教育记录数据访问层：审核列表联查教师姓名/部门
package cn.skye17.teacherphoto.mapper;

import cn.skye17.teacherphoto.entity.EduRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface EduRecordMapper extends BaseMapper<EduRecord> {

    /** 审核列表：join 教师表取姓名与部门，支持按部门/状态筛选，待审核优先 */
    @Select("<script>" +
            "SELECT r.*, t.name AS teacher_name, t.dept AS dept " +
            "FROM t_edu_record r LEFT JOIN t_teacher t ON r.emp_no = t.emp_no " +
            "<where>" +
            "<if test='dept != null and dept != \"\"'> AND t.dept = #{dept}</if>" +
            "<if test='status != null and status != \"\"'> AND r.status = #{status}</if>" +
            "</where>" +
            " ORDER BY FIELD(r.status, '待审核', '已驳回', '已审核'), r.id DESC" +
            "</script>")
    List<EduRecord> selectForManage(@Param("dept") String dept,
                                    @Param("status") String status);

    /** 批量统计附件数 */
    @Select("<script>" +
            "SELECT record_id AS recordId, COUNT(*) AS cnt FROM t_edu_record_file " +
            "WHERE record_id IN " +
            "<foreach collection='ids' item='i' open='(' separator=',' close=')'>#{i}</foreach> " +
            "GROUP BY record_id" +
            "</script>")
    List<Map<String, Object>> countFiles(@Param("ids") List<Long> ids);
}
