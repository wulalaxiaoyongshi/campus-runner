package com.campus.runner.modules.file.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.file.dto.AdminFilePageQueryDTO;
import com.campus.runner.modules.file.vo.FilePreviewResource;
import com.campus.runner.modules.file.vo.FileUploadVO;
import com.campus.runner.modules.file.vo.FileVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件资源业务接口。
 */
public interface FileResourceService {

    /**
     * 小程序上传文件。
     *
     * @param file 上传文件
     * @param bizType 业务类型
     * @return 上传结果
     */
    FileUploadVO uploadAppFile(MultipartFile file, Integer bizType);

    /**
     * 小程序预览文件。
     *
     * @param fileId 文件 ID
     * @return 文件流资源
     */
    FilePreviewResource previewAppFile(Long fileId);

    /**
     * 后台分页查询文件列表。
     *
     * @param queryDTO 查询条件
     * @return 文件分页
     */
    PageResult<FileVO> pageAdminFiles(AdminFilePageQueryDTO queryDTO);

    /**
     * 后台预览文件。
     *
     * @param fileId 文件 ID
     * @return 文件流资源
     */
    FilePreviewResource previewAdminFile(Long fileId);
}