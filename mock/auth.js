// @author skye17
// 认证 mock：POST /api/auth/login
// 登录成功返回 token + user（user 脱敏，不含密码）
export default [
    {
        url: '/api/auth/login',
        method: 'post',
        response: ({ body }) => {
            const { userId, password } = body || {}

            // 极简校验：密码非空即登录成功，真实角色由 userId 决定
            if (!userId || !password) {
                return { code: 400, message: '账号或密码不能为空', data: null }
            }

            const roleMap = {
                admin: { role: 'admin', dept: '校级' },
                dept: { role: 'dept', dept: '智能控制与应用' },
                teacher: { role: 'teacher', dept: '智能控制与应用' }
            }

            // 演示账号带数字后缀（dept01 / teacher01），按前缀识别角色，
            // 否则会全部落到教师角色，登录后菜单与预期不一致
            const presetKey = ['admin', 'dept', 'teacher']
                .find(k => new RegExp(`^${k}`, 'i').test(String(userId))) || 'teacher'
            const preset = roleMap[presetKey]
            const user = {
                userId,
                name: `Mock ${userId}`,
                dept: preset.dept,
                role: preset.role,
                empNo: preset.role === 'teacher' ? 'T1001' : null,
                status: 1
            }

            return {
                code: 200,
                message: 'ok',
                data: {
                    token: `mock-token-${Date.now()}-${userId}`,
                    user
                }
            }
        }
    }
]
