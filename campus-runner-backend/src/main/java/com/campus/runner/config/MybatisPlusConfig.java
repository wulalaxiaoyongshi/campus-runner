package com.campus.runner.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * 作用：
 * 1. 注册分页插件。
 * 2. 注册防全表更新/删除插件。
 *
 * 企业级注意：
 * 没有 where 条件的 update/delete 非常危险，BlockAttackInnerInterceptor 可以拦截这类误操作。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 防止全表 update/delete。
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());

        // 分页插件：适配 MySQL。
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));

        return interceptor;
    }
}
