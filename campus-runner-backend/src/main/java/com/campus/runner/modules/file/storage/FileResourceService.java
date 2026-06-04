package com.campus.runner.modules.file.storage;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.file.dto.AdminFilePageQueryDTO;
import com.campus.runner.modules.file.vo.FilePreviewResource;
import com.campus.runner.modules.file.vo.FileUploadVO;
import com.campus.runner.modules.file.vo.FileVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件资源业务接口。
 *
 * 注意：
 * 你当前项目里这个接口放在 storage 包下。
 * 后续可以再迁移到 service 包，但现在先保持不动，避免大面积改 import。
 */
public interface FileResourceService {

    /**
     * 小程序上传文件。
     *
     * @param file 上传文件
     * @param bizType 业务类型
     * @param accessLevel 访问级别：1私有，2公开，可为空
     * @return 上传结果
     */
    FileUploadVO uploadAppFile(MultipartFile file, Integer bizType, Integer accessLevel);

    /**
     * 小程序预览文件。
     */
    FilePreviewResource previewAppFile(Long fileId);

    /**
     * 后台分页查询文件。
     */
    PageResult<FileVO> pageAdminFiles(AdminFilePageQueryDTO queryDTO);

    /**
     * 后台预览文件。
     */
    FilePreviewResource previewAdminFile(Long fileId);
}