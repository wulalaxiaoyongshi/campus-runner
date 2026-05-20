package com.campus.runner;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 校园跑跑后端启动类。
 *
 * 说明：
 * 1. @SpringBootApplication 标记这是一个 Spring Boot 应用入口。
 * 2. @MapperScan 扫描所有业务模块下的 mapper 接口。
 * 3. 当前阶段只验证基础工程能正常启动，不写具体业务接口。
 */
@MapperScan("com.campus.runner.modules.*.mapper")
@SpringBootApplication
public class CampusRunnerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusRunnerApplication.class, args);
    }
}
