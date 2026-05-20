package com.campus.runner.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 系统默认数据配置。
 *
 * 作用：
 * 1. 第一版系统只服务一个学校、一个校区/小区。
 * 2. 小程序首次登录创建用户时，默认写入 schoolId 和 campusId。
 * 3. 后续如果支持多学校、多校区，可以改为前端选择或后台配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.default-data")
public class AppDefaultProperties {

    /**
     * 默认学校 ID。
     */
    private Long schoolId = 1L;

    /**
     * 默认校区/小区 ID。
     */
    private Long campusId = 1L;
}