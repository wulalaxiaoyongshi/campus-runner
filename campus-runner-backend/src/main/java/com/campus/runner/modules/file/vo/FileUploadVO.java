package com.campus.runner.modules.file.vo;

import lombok.Data;

/**
 * App 文件上传响应 VO。
 *
 * 对应接口：
 * POST /app-api/v1/files
 *
 * 说明：
 * 1. 私有文件主要使用 previewUrl，需要登录鉴权。
 * 2. 公开文件主要使用 fileUrl，例如头像。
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
     * 业务类型：
     * 1 学生证照片
     * 2 投诉证据
     * 3 取件凭证
     * 4 送达凭证
     * 5 其他
     */
    private Integer bizType;

    /**
     * 访问级别：
     * 1 私有
     * 2 公开
     */
    private Integer accessLevel;

    /**
     * 公开访问 URL。
     *
     * 头像必须使用 fileUrl。
     * 因为微信小程序 image 标签不能携带 Authorization 请求头。
     */
    private String fileUrl;

    /**
     * 鉴权预览地址。
     *
     * 学生证、投诉证据、取件凭证、送达凭证等私有文件使用 previewUrl。
     */
    private String previewUrl;
}