// @author skye17
// Redis 缓存配置：用 Spring Cache 注解（@Cacheable/@CacheEvict）把热点查询数据放到 Redis
//
// 为什么加这一层？
//   画像页一次要查教师档案、五维得分、培训记录、学时目标、计划任务，
//   MySQL 连接池只有 20 个连接，1000 人同时刷新页面时请求会排队等连接（实测单接口耗时可达 1 秒）。
//   这些数据"读多写少、变动慢"，放进 Redis 后绝大多数请求在内存里就返回，
//   数据库只处理缓存未命中的回源查询，并发能力提升一个数量级。
//
// 三个工程化细节（面试/教学都常问）：
//   1. 序列化：值用 JSON 存（Redis 里能直接看懂），并写入 @class 类型信息，反序列化才能还原 DTO；
//   2. 过期时间：不同数据分别设置 TTL，既避免内存无限增长，也能让数据最终一致；
//   3. 缓存降级：Redis 挂掉时 CacheErrorHandler 只记日志、不抛异常，接口自动回退查数据库。
package cn.skye17.teacherphoto.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.CacheResolver;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.cache.interceptor.SimpleCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Configuration
@EnableCaching // 开启注解缓存：没有它 @Cacheable 不生效（这是最常见的"缓存没起作用"原因）
public class RedisCacheConfig implements CachingConfigurer {

    /** 各缓存名的过期时间：变化越慢的数据 TTL 越长 */
    private static final Map<String, Duration> TTL = new HashMap<>();

    static {
        TTL.put("dimension", Duration.ofHours(1));   // 五个维度名称：一年也改不了一次
        TTL.put("dept", Duration.ofHours(1));        // 部门字典：全站下拉框共用，低频变更
        TTL.put("deptStats", Duration.ofMinutes(10));// 部门统计聚合：评分变化后 TTL 内自动更新
        TTL.put("teacher", Duration.ofMinutes(10));  // 教师档案：管理端会编辑，TTL 短一些
        TTL.put("score", Duration.ofMinutes(10));    // 五维得分：评审核录入后需要尽快可见
        TTL.put("training", Duration.ofMinutes(30)); // 培训聚合结果：计算量最大，缓存久一点
        TTL.put("planTask", Duration.ofMinutes(30)); // 计划任务清单
    }

    /** 没有单独配置的缓存名走这个默认值 */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

    /**
     * 缓存管理器：决定"缓存存到哪（Redis）、键值怎么序列化、多久过期"
     * Spring Boot 自动装配的 RedisCacheManager 用的是 JDK 序列化（Redis 里是乱码），
     * 这里换成 JSON，方便用 redis-cli 直接查看缓存内容
     */
    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DEFAULT_TTL)
                .disableCachingNullValues() // 不缓存 null：否则"查不到"也会被缓存，脏数据无法自动恢复
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer())) // 键用纯字符串，redis-cli 里可读
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(cacheObjectMapper())));

        // 每个缓存名单独一份配置（相同配置对象可复用，这里按 TTL 生成）
        Map<String, RedisCacheConfiguration> perCache = new HashMap<>();
        TTL.forEach((name, ttl) -> perCache.put(name, base.entryTtl(ttl)));

        return RedisCacheManager.builder(factory)
                .cacheDefaults(base)
                .withInitialCacheConfigurations(perCache)
                .build();
    }

    /**
     * 缓存专用的 ObjectMapper：
     *   - 注册 JavaTimeModule：Teacher.employDate 是 LocalDate，不注册会序列化失败；
     *   - 开启 default typing：JSON 里带上 @class，反序列化才能还原成 TrainingProfileDTO 等具体类型，
     *     否则读回来只是 LinkedHashMap，业务层会报 ClassCastException。
     */
    private ObjectMapper cacheObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
        return mapper;
    }

    /**
     * 以下三个方法返回 null 表示"沿用 Spring 默认实现"：
     * 缓存管理器用上面 @Bean 定义的 RedisCacheManager，键生成器用默认的 SimpleKeyGenerator
     */
    @Override
    public CacheManager cacheManager() {
        return null;
    }

    @Override
    public KeyGenerator keyGenerator() {
        return null;
    }

    @Override
    public CacheResolver cacheResolver() {
        return null;
    }

    /**
     * 缓存异常降级：Redis 不可用时不能让业务接口跟着挂。
     * 默认的 SimpleCacheErrorHandler 会直接把异常抛给调用方（页面报 500），
     * 这里改成"记日志 + 吞掉异常"，请求继续走数据库，只是变慢一点。
     */
    @Override
    public CacheErrorHandler errorHandler() {
        return new SimpleCacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                log.warn("缓存读取失败，已回退数据库查询 cache={} key={} 原因={}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("缓存写入失败，本次结果不缓存 cache={} key={} 原因={}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                log.warn("缓存清理失败 cache={} key={} 原因={}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                log.warn("缓存清空失败 cache={} 原因={}", cache.getName(), exception.getMessage());
            }
        };
    }
}
