// @author skye17
// Token 服务：登录签发不透明 token，存 Redis（auth:token:{token} -> userId），12 小时过期。
// 不透明 token 相比 JWT 的好处：服务端可随时注销（退出登录 / 停用账号后立刻失效），
// 且 token 本身不携带任何用户信息，泄露后无法被解析出权限。
package cn.skye17.teacherphoto.service;

import cn.skye17.teacherphoto.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TokenService {

    /** Redis 键前缀，便于按 auth:token:* 批量排查/清理 */
    private static final String KEY_PREFIX = "auth:token:";

    /** 登录有效期：12 小时 */
    private static final Duration TTL = Duration.ofHours(12);

    private final StringRedisTemplate redisTemplate;

    /** 签发 token：UUID 去掉横线，写入 Redis 后返回给前端 */
    public String createToken(User user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(KEY_PREFIX + token, user.getUserId(), TTL);
        return token;
    }

    /** 解析 token：有效返回登录工号，无效/过期返回 null */
    public String resolveUserId(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return redisTemplate.opsForValue().get(KEY_PREFIX + token);
    }

    /** 退出登录：删除 token，旧 token 立即失效 */
    public void removeToken(String token) {
        if (token != null && !token.isBlank()) {
            redisTemplate.delete(KEY_PREFIX + token);
        }
    }
}
