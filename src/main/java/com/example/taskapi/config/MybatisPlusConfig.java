package com.example.taskapi.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置：分页插件的开关就在这里。
 *
 * <p>没有这个 Bean 会发生什么（本周最坑的一条）：
 * {@code selectPage} 不报错，但生成的 SQL 不带 LIMIT，
 * 返回的 records 永远是全表，total 永远是全量条数 —— 静默失效，非常难查。
 *
 * <p>另一个前提：pom 里必须有 mybatis-plus-jsqlparser 依赖
 * （3.5.9 起 PaginationInnerInterceptor 依赖它做 SQL 解析）。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
