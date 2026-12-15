// @author skye17
// 评价维度 mock：GET /api/dimensions
// 返回 5 个维度，含名称和默认分数（真实后端返回名称数组，此处扩展便于前端联调）
export default [
    {
        url: '/api/dimensions',
        method: 'get',
        response: () => ({
            code: 200,
            message: 'ok',
            data: [
                { name: '师德师风', defaultScore: 85 },
                { name: '教学实绩', defaultScore: 80 },
                { name: '科研产出', defaultScore: 75 },
                { name: '专业发展', defaultScore: 78 },
                { name: '教育服务', defaultScore: 82 }
            ]
        })
    }
]
