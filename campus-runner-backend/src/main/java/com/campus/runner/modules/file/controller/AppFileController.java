package com.campus.runner.modules.file.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.file.service.FileResourceService;
import com.campus.runner.modules.file.vo.FilePreviewResource;
import com.campus.runner.modules.file.vo.FileUploadVO;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

/**
 * 小程序文件接口。
 *
 * 接口：
 * 1. POST /app-api/v1/files
 * 2. GET  /app-api/v1/files/{fileId}/preview
 */
@Validated
@RestController
@RequestMapping("/app-api/v1/files")
@RequiredArgsConstructor
public class AppFileController {

    private final FileResourceService fileResourceService;

    /**
     * 小程序上传文件。
     *
     * 请求类型：
     * multipart/form-data
     *
     * 参数：
     * file    上传文件
     * bizType 业务类型
     *
     * @param file 上传文件
     * @param bizType 业务类型
     * @return 文件上传结果
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FileUploadVO> uploadFile(@RequestPart("file") MultipartFile file,
                                           @RequestParam("bizType") Integer bizType) {
        StpKit.APP.checkLogin();

        return Result.success(fileResourceService.uploadAppFile(file, bizType));
    }

    /**
     * 小程序预览文件。
     *
     * 业务规则：
     * 1. 必须 App 登录。
     * 2. 私有文件只允许上传人本人访问。
     * 3. 返回文件二进制流，不包 Result。
     *
     * @param fileId 文件 ID
     * @return 文件流
     */
    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> previewFile(@PathVariable @Positive(message = "文件ID必须大于0") Long fileId) {
        StpKit.APP.checkLogin();

        FilePreviewResource previewResource = fileResourceService.previewAppFile(fileId);

        return buildFileResponse(previewResource);
    }

    private ResponseEntity<Resource> buildFileResponse(FilePreviewResource previewResource) {
        MediaType mediaType = MediaType.parseMediaType(previewResource.getMimeType());

        ContentDisposition contentDisposition = ContentDisposition.inline()
                .filename(previewResource.getOriginalName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(previewResource.getFileSize())
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
                .body(previewResource.getResource());
    }
}