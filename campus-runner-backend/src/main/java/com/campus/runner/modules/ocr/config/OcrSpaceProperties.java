package com.campus.runner.modules.ocr.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * OCR.space 免费 OCR API 配置。
 *
 * 配置前缀：
 * campus-runner.ocr.ocr-space
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.ocr.ocr-space")
public class OcrSpaceProperties {

    /**
     * 是否启用 OCR.space。
     */
    private Boolean enabled = false;

    /**
     * OCR.space POST 接口地址。
     */
    private String endpoint = "https://api.ocr.space/parse/image";

    /**
     * OCR.space API Key。
     *
     * 注意：
     * 不要写死在代码里，使用环境变量 OCR_SPACE_API_KEY。
     */
    private String apiKey;

    /**
     * 识别语言。
     *
     * chs：简体中文
     * eng：英文
     */
    private String language = "chs";

    /**
     * OCR 引擎。
     *
     * 第一版使用 2。
     */
    private Integer ocrEngine = 2;

    /**
     * 免费版建议限制 1MB。
     */
    private Long maxFileSizeBytes = 1024 * 1024L;
}