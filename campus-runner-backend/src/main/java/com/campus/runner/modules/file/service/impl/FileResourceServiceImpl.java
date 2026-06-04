package com.campus.runner.modules.file.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.config.FileUploadProperties;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.file.dto.AdminFilePageQueryDTO;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.enums.FileAccessLevelEnum;
import com.campus.runner.modules.file.enums.FileBindStatusEnum;
import com.campus.runner.modules.file.enums.FileBizTypeEnum;
import com.campus.runner.modules.file.enums.FileStatusEnum;
import com.campus.runner.modules.file.enums.FileUploaderTypeEnum;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.file.service.FileResourceService;
import com.campus.runner.modules.file.storage.FileStorageService;
import com.campus.runner.modules.file.storage.StoredFile;
import com.campus.runner.modules.file.vo.FilePreviewResource;
import com.campus.runner.modules.file.vo.FileUploadVO;
import com.campus.runner.modules.file.vo.FileVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLConnection;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * 文件资源业务实现类。
 *
 * 设计目标：
 * 1. App 上传文件。
 * 2. App 鉴权预览文件。
 * 3. Admin 分页查询文件。
 * 4. Admin 鉴权预览文件。
 * 5. 存储层可替换，本地磁盘、OSS、COS、MinIO 不影响 Controller。
 */
@Service
@RequiredArgsConstructor
public class FileResourceServiceImpl implements FileResourceService {

    private final FileResourceMapper fileResourceMapper;
    private final SysUserMapper sysUserMapper;
    private final AdminUserMapper adminUserMapper;
    private final FileStorageService fileStorageService;
    private final FileUploadProperties fileUploadProperties;

    /**
     * 小程序上传文件。
     *
     * 业务流程：
     * 1. 校验 App 登录态。
     * 2. 校验当前用户是否存在且启用。
     * 3. 校验文件不能为空。
     * 4. 校验文件大小。
     * 5. 校验业务类型。
     * 6. 校验扩展名白名单。
     * 7. 计算 SHA-256。
     * 8. 同用户、同业务类型、同 SHA-256、未绑定且未过期文件命中时，直接返回已有文件，减少重复上传。
     * 9. 写入本地磁盘。
     * 10. 写入 file_resource 表。
     *
     * 注意：
     * 文件写入磁盘不是数据库事务资源。
     * 所以如果数据库插入失败，需要手动删除刚写入的文件。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileUploadVO uploadAppFile(MultipartFile file, Integer bizType) {
        Long appUserId = getCurrentAppUserId();
        SysUser currentUser = getEnabledAppUser(appUserId);

        validateFile(file);
        validateBizType(bizType);

        String originalName = normalizeOriginalName(file.getOriginalFilename());
        String fileExt = getFileExt(originalName);
        validateFileExt(fileExt);

        byte[] bytes = readFileBytes(file);
        validateFileSize(bytes.length);

        String sha256 = sha256Hex(bytes);
        String mimeType = resolveMimeType(originalName, file.getContentType());

        FileResource reusableFile = findReusableUnboundFile(
                appUserId,
                FileUploaderTypeEnum.APP_USER.getCode(),
                bizType,
                sha256
        );

        if (reusableFile != null) {
            return toFileUploadVO(reusableFile);
        }

        StoredFile storedFile = null;

        try {
            storedFile = fileStorageService.store(
                    bytes,
                    originalName,
                    fileExt,
                    mimeType,
                    bizType,
                    FileUploaderTypeEnum.APP_USER.getCode(),
                    appUserId,
                    sha256
            );

            LocalDateTime now = LocalDateTime.now();

            FileResource fileResource = new FileResource();
            fileResource.setFileKey(storedFile.getFileKey());
            fileResource.setOriginalName(originalName);
            fileResource.setFileExt(fileExt);
            fileResource.setFileSha256(sha256);
            fileResource.setStorageType(storedFile.getStorageType());
            fileResource.setBucketName(storedFile.getBucketName());
            fileResource.setFileUrl(storedFile.getFileUrl());
            fileResource.setFilePath(storedFile.getFilePath());
            fileResource.setMimeType(mimeType);
            fileResource.setFileSize((long) bytes.length);
            fileResource.setBizType(bizType);
            fileResource.setUploaderId(appUserId);
            fileResource.setUploaderType(FileUploaderTypeEnum.APP_USER.getCode());
            fileResource.setAccessLevel(resolveAccessLevel(bizType));
            fileResource.setBindStatus(FileBindStatusEnum.UNBOUND.getCode());
            fileResource.setExpireTime(now.plusDays(fileUploadProperties.getTemporaryExpireDays()));
            fileResource.setFileStatus(FileStatusEnum.NORMAL.getCode());
            fileResource.setCreateTime(now);
            fileResource.setUpdateTime(now);
            fileResource.setCreateUser(appUserId);
            fileResource.setUpdateUser(appUserId);
            fileResource.setDeleted(0L);

            int rows = fileResourceMapper.insert(fileResource);
            if (rows != 1 || fileResource.getId() == null) {
                throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "文件记录保存失败");
            }

            return toFileUploadVO(fileResource);
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(storedFile);
            throw ex;
        }
    }

    /**
     * 小程序预览文件。
     *
     * 第一版访问规则：
     * 1. 必须 App 登录。
     * 2. 文件必须存在、正常、未删除。
     * 3. 私有文件仅允许上传人本人访问。
     * 4. 公开文件允许已登录 App 用户访问。
     *
     * 后续订单、投诉、跑腿员申请绑定文件后，
     * 可以在这里扩展“订单发布人、接单跑腿员、投诉相关用户可访问”。
     */
    @Override
    public FilePreviewResource previewAppFile(Long fileId) {
        Long appUserId = getCurrentAppUserId();
        getEnabledAppUser(appUserId);

        FileResource fileResource = getNormalFile(fileId);
        checkFileNotExpired(fileResource);

        boolean isOwner = FileUploaderTypeEnum.APP_USER.getCode().equals(fileResource.getUploaderType())
                && appUserId.equals(fileResource.getUploaderId());

        boolean isPublic = FileAccessLevelEnum.PUBLIC.getCode().equals(fileResource.getAccessLevel());

        if (!isOwner && !isPublic) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限访问该文件");
        }

        return buildPreviewResource(fileResource);
    }

    /**
     * 后台分页查询文件列表。
     */
    @Override
    public PageResult<FileVO> pageAdminFiles(AdminFilePageQueryDTO queryDTO) {
        getCurrentEnabledAdmin();

        if (queryDTO == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "查询参数不能为空");
        }

        Long pageNo = queryDTO.getPageNo() == null ? 1L : queryDTO.getPageNo();
        Long pageSize = queryDTO.getPageSize() == null ? 10L : queryDTO.getPageSize();

        if (pageNo < 1) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "pageNo 不能小于 1");
        }

        if (pageSize < 1 || pageSize > 100) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "pageSize 必须在 1 到 100 之间");
        }

        LambdaQueryWrapper<FileResource> queryWrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getOriginalName())) {
            queryWrapper.like(FileResource::getOriginalName, queryDTO.getOriginalName().trim());
        }

        if (queryDTO.getBizType() != null) {
            queryWrapper.eq(FileResource::getBizType, queryDTO.getBizType());
        }

        if (queryDTO.getUploaderId() != null) {
            queryWrapper.eq(FileResource::getUploaderId, queryDTO.getUploaderId());
        }

        if (queryDTO.getUploaderType() != null) {
            queryWrapper.eq(FileResource::getUploaderType, queryDTO.getUploaderType());
        }

        if (queryDTO.getAccessLevel() != null) {
            queryWrapper.eq(FileResource::getAccessLevel, queryDTO.getAccessLevel());
        }

        if (queryDTO.getBindStatus() != null) {
            queryWrapper.eq(FileResource::getBindStatus, queryDTO.getBindStatus());
        }

        if (queryDTO.getFileStatus() != null) {
            queryWrapper.eq(FileResource::getFileStatus, queryDTO.getFileStatus());
        }

        if (queryDTO.getBeginTime() != null) {
            queryWrapper.ge(FileResource::getCreateTime, queryDTO.getBeginTime());
        }

        if (queryDTO.getEndTime() != null) {
            queryWrapper.le(FileResource::getCreateTime, queryDTO.getEndTime());
        }

        queryWrapper.orderByDesc(FileResource::getCreateTime);
        queryWrapper.orderByDesc(FileResource::getId);

        IPage<FileResource> page = fileResourceMapper.selectPage(new Page<>(pageNo, pageSize), queryWrapper);

        List<FileVO> records = page.getRecords()
                .stream()
                .map(this::toFileVO)
                .toList();

        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    /**
     * 后台预览文件。
     *
     * 后台权限在 Controller 中通过 Sa-Token 校验。
     * Service 层只负责校验管理员状态和文件状态。
     */
    @Override
    public FilePreviewResource previewAdminFile(Long fileId) {
        getCurrentEnabledAdmin();

        FileResource fileResource = getNormalFile(fileId);

        return buildPreviewResource(fileResource);
    }

    private FilePreviewResource buildPreviewResource(FileResource fileResource) {
        Resource resource = fileStorageService.load(fileResource);

        return new FilePreviewResource(
                resource,
                fileResource.getOriginalName(),
                fileResource.getMimeType(),
                fileResource.getFileSize()
        );
    }

    private FileResource getNormalFile(Long fileId) {
        if (fileId == null || fileId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件ID不合法");
        }

        FileResource fileResource = fileResourceMapper.selectById(fileId);

        if (fileResource == null || isDeleted(fileResource.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "文件不存在");
        }

        if (!FileStatusEnum.NORMAL.getCode().equals(fileResource.getFileStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "文件已被禁用");
        }

        return fileResource;
    }

    private FileResource findReusableUnboundFile(Long uploaderId,
                                                 Integer uploaderType,
                                                 Integer bizType,
                                                 String sha256) {
        if (!StringUtils.hasText(sha256)) {
            return null;
        }

        LambdaQueryWrapper<FileResource> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FileResource::getUploaderId, uploaderId);
        queryWrapper.eq(FileResource::getUploaderType, uploaderType);
        queryWrapper.eq(FileResource::getBizType, bizType);
        queryWrapper.eq(FileResource::getFileSha256, sha256);
        queryWrapper.eq(FileResource::getBindStatus, FileBindStatusEnum.UNBOUND.getCode());
        queryWrapper.eq(FileResource::getFileStatus, FileStatusEnum.NORMAL.getCode());
        queryWrapper.and(wrapper -> wrapper
                .isNull(FileResource::getExpireTime)
                .or()
                .gt(FileResource::getExpireTime, LocalDateTime.now())
        );
        queryWrapper.orderByDesc(FileResource::getId);
        queryWrapper.last("LIMIT 1");

        FileResource fileResource = fileResourceMapper.selectOne(queryWrapper);

        if (fileResource == null) {
            return null;
        }

        try {
            fileStorageService.load(fileResource);
            return fileResource;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "上传文件不能为空");
        }
    }

    private void validateFileSize(long fileSize) {
        Long maxFileSizeBytes = fileUploadProperties.getMaxFileSizeBytes();

        if (maxFileSizeBytes != null && fileSize > maxFileSizeBytes) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件大小不能超过 " + maxFileSizeBytes + " 字节");
        }
    }

    private void validateBizType(Integer bizType) {
        if (!FileBizTypeEnum.isValid(bizType)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件业务类型不合法");
        }
    }

    private void validateFileExt(String fileExt) {
        if (!StringUtils.hasText(fileExt)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件扩展名不能为空");
        }

        List<String> allowedExtensions = fileUploadProperties.getAllowedExtensions();
        if (CollectionUtils.isEmpty(allowedExtensions)) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "文件上传白名单未配置");
        }

        boolean allowed = allowedExtensions.stream()
                .filter(StringUtils::hasText)
                .map(item -> item.toLowerCase(Locale.ROOT))
                .anyMatch(item -> item.equals(fileExt.toLowerCase(Locale.ROOT)));

        if (!allowed) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "不支持的文件类型：" + fileExt);
        }
    }

    private byte[] readFileBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "读取上传文件失败");
        }
    }

    private String normalizeOriginalName(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "原始文件名不能为空");
        }

        String originalName = StringUtils.cleanPath(originalFilename.trim());

        if (originalName.contains("..") || originalName.contains("/") || originalName.contains("\\")) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件名不合法");
        }

        if (originalName.length() > 255) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件名长度不能超过 255");
        }

        return originalName;
    }

    private String getFileExt(String originalName) {
        int dotIndex = originalName.lastIndexOf(".");
        if (dotIndex < 0 || dotIndex == originalName.length() - 1) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件必须包含扩展名");
        }

        String fileExt = originalName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);

        if (fileExt.length() > 32) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件扩展名过长");
        }

        return fileExt;
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (Exception ex) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "计算文件摘要失败");
        }
    }

    private String resolveMimeType(String originalName, String contentType) {
        String guessed = URLConnection.guessContentTypeFromName(originalName);

        if (StringUtils.hasText(guessed)) {
            return guessed;
        }

        if (StringUtils.hasText(contentType)) {
            return contentType;
        }

        return "application/octet-stream";
    }

    private Integer resolveAccessLevel(Integer bizType) {
        /*
         * 第一版上传的学生证、投诉证据、取件凭证、送达凭证都按私有文件处理。
         * 后续如头像、公告图片等可根据 bizType 调整为 PUBLIC。
         */
        return FileAccessLevelEnum.PRIVATE.getCode();
    }

    private void checkFileNotExpired(FileResource fileResource) {
        if (FileBindStatusEnum.UNBOUND.getCode().equals(fileResource.getBindStatus())
                && fileResource.getExpireTime() != null
                && fileResource.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "文件已过期");
        }
    }

    private Long getCurrentAppUserId() {
        Object loginId = StpKit.APP.getLoginId();
        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
        }

        return Long.valueOf(loginId.toString());
    }

    private SysUser getEnabledAppUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND, "小程序用户不存在");
        }

        if (!UserStatusEnum.ENABLED.getCode().equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED);
        }

        return user;
    }

    private AdminUser getCurrentEnabledAdmin() {
        Object loginId = StpKit.ADMIN.getLoginId();
        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
        }

        Long adminId = Long.valueOf(loginId.toString());

        AdminUser adminUser = adminUserMapper.selectById(adminId);
        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!Integer.valueOf(1).equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        return adminUser;
    }

    private FileUploadVO toFileUploadVO(FileResource fileResource) {
        FileUploadVO vo = new FileUploadVO();
        vo.setFileId(fileResource.getId());
        vo.setOriginalName(fileResource.getOriginalName());
        vo.setFileExt(fileResource.getFileExt());
        vo.setMimeType(fileResource.getMimeType());
        vo.setFileSize(fileResource.getFileSize());
        vo.setBizType(fileResource.getBizType());
        vo.setPreviewUrl("/app-api/v1/files/" + fileResource.getId() + "/preview");
        return vo;
    }

    private FileVO toFileVO(FileResource fileResource) {
        FileVO vo = new FileVO();
        vo.setFileId(fileResource.getId());
        vo.setOriginalName(fileResource.getOriginalName());
        vo.setFileExt(fileResource.getFileExt());
        vo.setMimeType(fileResource.getMimeType());
        vo.setFileSize(fileResource.getFileSize());
        vo.setBizType(fileResource.getBizType());
        vo.setUploaderId(fileResource.getUploaderId());
        vo.setUploaderType(fileResource.getUploaderType());
        vo.setAccessLevel(fileResource.getAccessLevel());
        vo.setBindStatus(fileResource.getBindStatus());
        vo.setFileStatus(fileResource.getFileStatus());
        vo.setCreateTime(fileResource.getCreateTime());
        vo.setPreviewUrl("/admin-api/v1/files/" + fileResource.getId() + "/preview");
        return vo;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }
}