package com.campus.runner.modules.file.storage;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.config.FileUploadProperties;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.enums.FileStorageTypeEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.UUID;

/**
 * 本地磁盘文件存储实现。
 *
 * 第一版使用本地磁盘。
 *
 * 文件保存结构示例：
 * ./uploads/app/2026/06/04/sha8-uuid.jpg
 *
 * 公开访问 URL 示例：
 * /uploads/app/2026/06/04/sha8-uuid.jpg
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalFileStorageService implements FileStorageService {

    private final FileUploadProperties fileUploadProperties;

    /**
     * 存储文件到本地磁盘。
     */
    @Override
    public StoredFile store(byte[] bytes,
                            String originalName,
                            String fileExt,
                            String mimeType,
                            Integer bizType,
                            Integer uploaderType,
                            Long uploaderId,
                            String sha256) {
        try {
            Path rootPath = Path.of(fileUploadProperties.getLocalPath()).toAbsolutePath().normalize();

            LocalDate today = LocalDate.now();
            String uploaderDir = uploaderType == 1 ? "app" : "admin";

            Path relativeDir = Path.of(
                    uploaderDir,
                    String.valueOf(today.getYear()),
                    String.format("%02d", today.getMonthValue()),
                    String.format("%02d", today.getDayOfMonth())
            );

            Path targetDir = rootPath.resolve(relativeDir).normalize();
            Files.createDirectories(targetDir);

            String safeExt = StringUtils.hasText(fileExt) ? fileExt.toLowerCase() : "bin";
            String shaPrefix = StringUtils.hasText(sha256) && sha256.length() >= 8
                    ? sha256.substring(0, 8)
                    : "unknown";

            String storedName = shaPrefix + "-" + UUID.randomUUID().toString().replace("-", "") + "." + safeExt;

            Path targetPath = targetDir.resolve(storedName).normalize();

            /*
             * 防止路径穿越。
             */
            if (!targetPath.startsWith(rootPath)) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件路径不合法");
            }

            Files.write(targetPath, bytes, StandardOpenOption.CREATE_NEW);

            String fileKey = relativeDir.resolve(storedName).toString().replace("\\", "/");

            /*
             * 这里必须生成 fileUrl。
             * 之前这里是 null，导致头像上传后小程序拿不到公开头像地址。
             */
            String fileUrl = buildPublicFileUrl(fileKey);

            return new StoredFile(
                    fileKey,
                    targetPath.toString(),
                    fileUrl,
                    null,
                    FileStorageTypeEnum.LOCAL.getCode()
            );
        } catch (IOException ex) {
            log.error("本地文件保存失败，originalName={}", originalName, ex);
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "文件保存失败");
        }
    }

    /**
     * 从本地磁盘加载文件。
     */
    @Override
    public Resource load(FileResource fileResource) {
        if (!StringUtils.hasText(fileResource.getFilePath())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "文件路径不存在");
        }

        Path filePath = Path.of(fileResource.getFilePath()).toAbsolutePath().normalize();
        Resource resource = new FileSystemResource(filePath);

        if (!resource.exists() || !resource.isReadable()) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "文件不存在或不可读");
        }

        return resource;
    }

    /**
     * 安静删除本地文件。
     */
    @Override
    public void deleteQuietly(StoredFile storedFile) {
        if (storedFile == null || !StringUtils.hasText(storedFile.getFilePath())) {
            return;
        }

        try {
            Files.deleteIfExists(Path.of(storedFile.getFilePath()));
        } catch (Exception ex) {
            log.warn("删除本地文件失败，filePath={}", storedFile.getFilePath(), ex);
        }
    }

    /**
     * 构建公开访问 URL。
     *
     * fileKey:
     * app/2026/06/04/a.jpg
     *
     * publicAccessPrefix:
     * /uploads
     *
     * result:
     * /uploads/app/2026/06/04/a.jpg
     */
    private String buildPublicFileUrl(String fileKey) {
        String prefix = fileUploadProperties.getPublicAccessPrefix();

        if (!StringUtils.hasText(prefix)) {
            prefix = "/uploads";
        }

        prefix = prefix.trim();

        if (prefix.endsWith("/")) {
            return prefix + fileKey;
        }

        return prefix + "/" + fileKey;
    }
}