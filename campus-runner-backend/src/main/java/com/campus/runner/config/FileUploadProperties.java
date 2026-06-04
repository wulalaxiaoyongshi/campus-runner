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
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.upload")
public class FileUploadProperties {

    /**
     * 本地文件存储根目录。
     */
    private String localPath = "./uploads";

    /**
     * 本地文件公开访问前缀。
     *
     * 本地开发：
     * /uploads
     *
     * 生产环境：
     * 可以换成 OSS 域名或 CDN 域名，例如：
     * https://cdn.xxx.com/uploads
     */
    private String publicAccessPrefix = "/uploads";

    /**
     * 单文件最大大小，单位字节。
     */
    private Long maxFileSizeBytes = 10 * 1024 * 1024L;

    /**
     * 临时文件过期天数。
     */
    private Integer temporaryExpireDays = 7;

    /**
     * 允许上传的扩展名。
     */
    private List<String> allowedExtensions = new ArrayList<>(
            Arrays.asList("jpg", "jpeg", "png", "webp", "pdf")
    );
}