package com.campus.runner.modules.file.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.core.io.Resource;

/**
 * 文件预览资源对象。
 *
 * 说明：
 * Controller 需要将它转换成 ResponseEntity<Resource> 返回给浏览器。
 */
@Data
@AllArgsConstructor
public class FilePreviewResource {

    /**
     * Spring 文件资源。
     */
    private Resource resource;

    /**
     * 原始文件名。
     */
    private String originalName;

    /**
     * MIME 类型。
     */
    private String mimeType;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;
}