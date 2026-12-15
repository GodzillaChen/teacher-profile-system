// @author skye17
// 部门统计 mock：GET /api/dept/stats?dept=xxx
// 返回 DeptStatsDTO 完整字段结构，对齐后端 DTO
export default [
    {
        url: '/api/dept/stats',
        method: 'get',
        response: ({ query }) => {
            const dept = query.dept || '智能控制与应用'
            return {
                code: 200,
                message: 'ok',
                data: {
                    dept,
                    teacherCount: 28,
                    schoolTeacherCount: 186,
                    passCount: 22,
                    excellentCount: 8,
                    heavy: 2,
                    medium: 3,
                    light: 4,

                    // 五维平均分对比
                    avgScores: [
                        { dim: '师德师风', deptAvg: 86.2, schoolAvg: 84.1 },
                        { dim: '教学实绩', deptAvg: 79.5, schoolAvg: 77.8 },
                        { dim: '科研产出', deptAvg: 74.3, schoolAvg: 72.6 },
                        { dim: '专业发展', deptAvg: 78.9, schoolAvg: 76.4 },
                        { dim: '教育服务', deptAvg: 83.1, schoolAvg: 81.5 }
                    ],

                    // 预警教师清单
                    warnTeachers: [
                        {
                            empNo: 'T1001', name: '张三', title: '讲师', level: 'heavy',
                            reasons: ['科研产出 56.8分', '专业发展 58.2分'], total: 62.3
                        },
                        {
                            empNo: 'T1002', name: '李四', title: '副教授', level: 'medium',
                            reasons: ['教育服务 64.5分'], total: 68.1
                        },
                        {
                            empNo: 'T1003', name: '王五', title: '讲师', level: 'medium',
                            reasons: ['教学实绩 66.3分'], total: 69.7
                        },
                        {
                            empNo: 'T1004', name: '赵六', title: '助教', level: 'light',
                            reasons: ['综合分 72.4 接近预警线'], total: 72.4
                        },
                        {
                            empNo: 'T1005', name: '孙七', title: '讲师', level: 'light',
                            reasons: ['综合分 73.1 接近预警线'], total: 73.1
                        },
                        {
                            empNo: 'T1006', name: '周八', title: '助教', level: 'light',
                            reasons: ['综合分 71.5 接近预警线'], total: 71.5
                        },
                        {
                            empNo: 'T1007', name: '吴九', title: '讲师', level: 'light',
                            reasons: ['综合分 74.2 接近预警线'], total: 74.2
                        },
                        {
                            empNo: 'T1008', name: '郑十', title: '助教', level: 'heavy',
                            reasons: ['科研产出 52.1分', '教学实绩 58.9分', '教育服务 55.6分'], total: 56.9
                        },
                        {
                            empNo: 'T1009', name: '陈十一', title: '讲师', level: 'medium',
                            reasons: ['专业发展 63.4分'], total: 67.2
                        }
                    ],

                    // 教师明细行
                    teachers: [
                        { empNo: 'T1001', name: '张三', dept, title: '讲师', teachYears: 5, education: '硕士', total: 62.3, level: '待提升' },
                        { empNo: 'T1002', name: '李四', dept, title: '副教授', teachYears: 10, education: '博士', total: 68.1, level: '待提升' },
                        { empNo: 'T1003', name: '王五', dept, title: '讲师', teachYears: 4, education: '硕士', total: 69.7, level: '待提升' },
                        { empNo: 'T1004', name: '赵六', dept, title: '助教', teachYears: 2, education: '硕士', total: 72.4, level: '良好' },
                        { empNo: 'T1005', name: '孙七', dept, title: '讲师', teachYears: 6, education: '硕士', total: 73.1, level: '良好' },
                        { empNo: 'T1006', name: '周八', dept, title: '助教', teachYears: 1, education: '硕士', total: 71.5, level: '良好' },
                        { empNo: 'T1007', name: '吴九', dept, title: '讲师', teachYears: 7, education: '博士', total: 74.2, level: '良好' },
                        { empNo: 'T1008', name: '郑十', dept, title: '助教', teachYears: 1, education: '硕士', total: 56.9, level: '待提升' },
                        { empNo: 'T1009', name: '陈十一', dept, title: '讲师', teachYears: 8, education: '博士', total: 67.2, level: '待提升' },
                        { empNo: 'T1010', name: '刘十二', dept, title: '副教授', teachYears: 12, education: '博士', total: 85.6, level: '优秀' }
                    ]
                }
            }
        }
    }
]
