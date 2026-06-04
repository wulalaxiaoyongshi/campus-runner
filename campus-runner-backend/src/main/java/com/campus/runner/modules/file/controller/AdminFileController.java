package com.campus.runner.modules.file.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.file.dto.AdminFilePageQueryDTO;
import com.campus.runner.modules.file.storage.FileResourceService;
import com.campus.runner.modules.file.vo.FilePreviewResource;
import com.campus.runner.modules.file.vo.FileVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * 后台文件管理接口。
 *
 * 接口：
 * 1. GET /admin-api/v1/files
 * 2. GET /admin-api/v1/files/{fileId}/preview
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/files")
@RequiredArgsConstructor
public class AdminFileController {

    private final FileResourceService fileResourceService;

    /**
     * 后台查询文件列表。
     *
     * 权限标识：
     * file:list
     *
     * @param queryDTO 查询参数
     * @return 文件分页数据
     */
    @GetMapping
    public Result<PageResult<FileVO>> pageFiles(@Valid AdminFilePageQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.FILE_LIST);

        return Result.success(fileResourceService.pageAdminFiles(queryDTO));
    }

    /**
     * 后台预览文件。
     *
     * 权限标识：
     * file:preview
     *
     * @param fileId 文件 ID
     * @return 文件流
     */
    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> previewFile(@PathVariable @Positive(message = "文件ID必须大于0") Long fileId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.FILE_PREVIEW);

        return buildFileResponse(fileResourceService.previewAdminFile(fileId));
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