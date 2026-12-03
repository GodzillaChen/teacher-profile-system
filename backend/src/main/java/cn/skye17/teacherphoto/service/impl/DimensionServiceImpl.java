// @author skye17
// 业务层实现：维度名称查询
// 说明：维度是低频变化的配置数据，但全站每个页面都会调用一次，1000 并发下也是热点，
// 因此放进 Redis（缓存名 dimension，1 小时过期，见 RedisCacheConfig）
package cn.skye17.teacherphoto.service.impl;

import cn.skye17.teacherphoto.entity.Dimension;
import cn.skye17.teacherphoto.mapper.DimensionMapper;
import cn.skye17.teacherphoto.service.DimensionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DimensionServiceImpl implements DimensionService {

    private final DimensionMapper dimensionMapper;

    /**
     * 查询五个维度名称
     * @Cacheable 执行顺序：先按 key 查 Redis -> 命中直接返回 -> 未命中才执行方法体并回写缓存
     */
    @Override
    @Cacheable(cacheNames = "dimension", key = "'all'")
    public List<String> listNames() {
        // 按 sort 升序取出后只保留名称列——前端只关心名字数组，顺序即雷达图/表格的展示顺序
        return dimensionMapper.selectList(
                        new LambdaQueryWrapper<Dimension>().orderByAsc(Dimension::getSort))
                .stream()
                .map(Dimension::getName)
                .toList();
    }
}
