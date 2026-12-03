// @author skye17
// 评价维度接口：给前端提供全站共用的五个能力维度
//
// 已实现接口：
//   GET /api/dimensions  返回维度名称数组（按 sort 升序）
package cn.skye17.teacherphoto.controller;

import cn.skye17.teacherphoto.common.Result;
import cn.skye17.teacherphoto.service.DimensionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dimensions")
@RequiredArgsConstructor
public class DimensionController {

    private final DimensionService dimensionService;

    /** 维度名称数组：雷达图/对比图/报告页的公共数据源 */
    @GetMapping
    public Result<List<String>> list() {
        return Result.ok(dimensionService.listNames());
    }
}
