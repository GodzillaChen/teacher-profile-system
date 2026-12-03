// @author skye17
// 公共配置 - API 封装层：评价维度等全站共用数据
// 维度存在数据库 t_dimension 表，改维度名称后前端所有页面下次进入自动生效
import http from './http.js'

/** 查询评价维度名称数组（按 sort 升序），如 ['教学实绩', '科研产出', ...] */
export function getDimensions() {
    return http.get('/api/dimensions')
}
