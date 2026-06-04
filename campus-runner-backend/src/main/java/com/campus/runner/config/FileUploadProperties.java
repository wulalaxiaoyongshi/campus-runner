package com.campus.runner.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 文件上传配置。
 *
 * 配置前缀：
 * campus-runner.upload
 *
 * 作用：
 * 1. 管理本地磁盘上传目录。
 * 2. 管理单文件大小限制。
 * 3. 管理允许上传的扩展名。
 * 4. 管理临时文件过期时间。
 *
 * 第一版使用本地磁盘存储。
 * 后续接入 OSS/COS/MinIO 时，不需要改 Controller，只需要新增 Storage 实现。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.upload")
public class FileUploadProperties {

    /**
     * 本地文件存储根目录。
     *
     * 示例：
     * ./uploads
     * D:/campus-runner/uploads
     * /data/campus-runner/uploads
     */
    private String localPath = "./uploads";

    /**
     * 单文件最大大小，单位字节。
     *
     * 默认 10MB。
     */
    private Long maxFileSizeBytes = 10 * 1024 * 1024L;

    /**
     * 临时文件过期天数。
     *
     * 上传后未绑定业务的数据，后续可以由定时任务清理。
     */
    private Integer temporaryExpireDays = 7;

    /**
     * 允许上传的扩展名。
     */
    private List<String> allowedExtensions = new ArrayList<>(
            Arrays.asList("jpg", "jpeg", "png", "webp", "pdf")
    );
}