// @author skye17
// 统一分页 DTO：把 MyBatis-Plus 的 IPage 转成前端熟悉的 { list, total, pageNum, pageSize, pages } 结构。
// 前端 http.js 拦截器拿到 Result.data 后可以直接解构出这五个字段渲染分页组件。
package cn.skye17.teacherphoto.common;

import lombok.Data;

import java.util.List;

@Data
public class PageResult<T> {
    /** 当前页数据列表 */
    private List<T> list;
    /** 总条数 */
    private long total;
    /** 当前页码（从 1 开始） */
    private int pageNum;
    /** 每页条数 */
    private int pageSize;
    /** 总页数 */
    private int pages;

    /** 手动组装（Service 自己查了 list + total 时用） */
    public static <T> PageResult<T> of(List<T> list, long total, int pageNum, int pageSize) {
        PageResult<T> p = new PageResult<>();
        p.list = list;
        p.total = total;
        p.pageNum = pageNum;
        p.pageSize = pageSize;
        p.pages = pageSize > 0 ? (int) Math.ceil((double) total / pageSize) : 0;
        return p;
    }

    /** 从 MyBatis-Plus 的 IPage 直接转换（最常用） */
    public static <T> PageResult<T> of(com.baomidou.mybatisplus.core.metadata.IPage<T> page) {
        PageResult<T> p = new PageResult<>();
        p.list = page.getRecords();
        p.total = page.getTotal();
        p.pageNum = (int) page.getCurrent();
        p.pageSize = (int) page.getSize();
        p.pages = (int) page.getPages();
        return p;
    }
}
