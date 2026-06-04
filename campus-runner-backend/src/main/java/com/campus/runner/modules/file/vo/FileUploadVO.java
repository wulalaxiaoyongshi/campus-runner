package com.campus.runner.modules.file.vo;

import lombok.Data;

/**
 * App 文件上传响应 VO。
 *
 * 对应接口：
 * POST /app-api/v1/files
 */
@Data
public class FileUploadVO {

    /**
     * 文件 ID。
     */
    private Long fileId;

    /**
     * 原始文件名。
     */
    private String originalName;

    /**
     * 文件扩展名。
     */
    private String fileExt;

    /**
     * 文件 MIME 类型。
     */
    private String mimeType;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;

    /**
     * 业务类型。
     */
    private Integer bizType;

    /**
     * 预览地址。
     *
     * 小程序端使用这个地址预览文件。
     */
    private String previewUrl;
}