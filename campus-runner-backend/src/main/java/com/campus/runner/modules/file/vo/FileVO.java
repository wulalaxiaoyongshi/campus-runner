package com.campus.runner.modules.file.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台文件列表 VO。
 *
 * 对应接口：
 * GET /admin-api/v1/files
 */
@Data
public class FileVO {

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
     * MIME 类型。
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
     * 上传人 ID。
     */
    private Long uploaderId;

    /**
     * 上传人类型。
     */
    private Integer uploaderType;

    /**
     * 访问级别。
     */
    private Integer accessLevel;

    /**
     * 绑定状态。
     */
    private Integer bindStatus;

    /**
     * 文件状态。
     */
    private Integer fileStatus;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 后台预览地址。
     */
    private String previewUrl;
}