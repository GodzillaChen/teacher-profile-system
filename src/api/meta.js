// @author skye17
// 公共配置 - API 封装层：评价维度等全站共用数据
// 维度存在数据库 t_dimension 表，改维度名称后前端所有页面下次进入自动生效
import http from './http.js'

/** 查询评价维度名称数组（按 sort 升序），如 ['教学实绩', '科研产出', ...] */
export async function getDimensions() {
    const list = await http.get('/api/dimensions')
    // 后端返回名称数组；mock 可能返回 { name, defaultScore } 对象，
    // 这里统一归一化为字符串数组，避免图表轴名渲染成 [object Object]
    return (Array.isArray(list) ? list : [])
        .map(d => (typeof d === 'string' ? d : d?.name))
        .filter(Boolean)
}
