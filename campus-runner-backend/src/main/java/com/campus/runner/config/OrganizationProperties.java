package com.campus.runner.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 学校校区配置。
 *
 * 技术点：
 * 1. @ConfigurationProperties：从 application.yml 读取配置。
 * 2. @Component：交给 Spring 容器管理。
 *
 * 用途：
 * 1. 小程序端 GET /app-api/v1/campus/current 不要求登录。
 * 2. 因此不能依赖当前用户，只能返回系统默认学校和默认校区。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.organization")
public class OrganizationProperties {

    /**
     * 默认学校 ID。
     *
     * 对应 school_info.id。
     */
    private Long defaultSchoolId = 1L;

    /**
     * 默认校区 ID。
     *
     * 对应 campus_info.id。
     */
    private Long defaultCampusId = 1L;
}