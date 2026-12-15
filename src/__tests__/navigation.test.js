// 导航 / 路由一致性测试
// @author skye17
// 重构后菜单、路由、角色权限分散在三个文件里，最容易出现的回归是：
//   「菜单点进去 404」或「菜单项与 meta.roles 不匹配导致被守卫弹回首页」
// 这里用静态断言把这三者的对应关系锁住，改动菜单或路由时会立即暴露问题
import { describe, it, expect } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import router from '@/router'
import { navigation, adminSettings } from '@/config/navigation'

describe('导航配置与路由表一致', () => {
    Object.entries(navigation).forEach(([role, groups]) => {
        groups.forEach(group => {
            group.items.forEach(item => {
                it(`${role} · ${group.label} · ${item.name} 能命中路由且角色匹配`, () => {
                    const resolved = router.resolve(item.to)
                    expect(resolved.name, `${item.to} 未匹配到路由`).toBeTruthy()
                    expect(resolved.meta.roles, `${item.to} 缺少 meta.roles`).toContain(role)
                })
            })
        })
    })

    adminSettings.forEach(item => {
        it(`设置入口 ${item.name} 仅校级可见且路由存在`, () => {
            const resolved = router.resolve(item.to)
            expect(resolved.name).toBeTruthy()
            expect(resolved.meta.roles).toEqual(['admin'])
        })
    })
})

describe('KeepAlive 名单与实际路由一致', () => {
    const shell = readFileSync(resolve(process.cwd(), 'src/layouts/AppShell.vue'), 'utf-8')
    const matched = shell.match(/const KEEP_ALIVE = \[([\s\S]*?)\]/)
    const names = matched
        ? matched[1].split(',').map(s => s.trim().replace(/['"]/g, '')).filter(Boolean)
        : []

    it('名单非空且每一项都是已注册的路由 name', () => {
        expect(names.length).toBeGreaterThan(0)
        const routeNames = new Set(router.getRoutes().map(r => r.name).filter(Boolean))
        names.forEach(name => expect(routeNames.has(name), `KeepAlive 中的 ${name} 不是有效路由名`).toBe(true))
    })
})
