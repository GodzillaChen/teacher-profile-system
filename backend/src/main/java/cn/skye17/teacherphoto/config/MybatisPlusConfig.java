// @author skye17
// MyBatis-Plus 配置：注册分页插件
// 没有这个插件时，page() 查询不会自动拼 LIMIT 语句，也无法统计总数；
// 1000 人并发场景下"必须分页"——一次性查全表既慢又占内存，分页把每次查询的
// 数据量限制在一页（10~20 条），单次查询毫秒级完成，线程快速释放
package cn.skye17.teacherphoto.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 指定数据库类型为 MySQL，插件会自动生成对应方言的分页语句（LIMIT offset, size）
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
