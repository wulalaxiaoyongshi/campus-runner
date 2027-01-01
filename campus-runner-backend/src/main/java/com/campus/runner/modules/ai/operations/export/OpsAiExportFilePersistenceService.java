package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.AiOpsExportJob;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.mapper.AiOpsExportJobMapper;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.file.storage.FileStorageService;
import com.campus.runner.modules.file.storage.StoredFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 物理文件写入在事务外，文件资源记录与任务成功状态在同一数据库事务。
 * 数据库事务失败时删除物理文件。
 */
@Service
@RequiredArgsConstructor
public class OpsAiExportFilePersistenceService {

    private static final Integer FILE_BIZ_TYPE_OTHER = 5;
    private static final Integer UPLOADER_TYPE_ADMIN = 2;
    private static final Integer ACCESS_LEVEL_PRIVATE = 1;
    private static final Integer BIND_STATUS_BOUND = 1;
    private static final Integer FILE_STATUS_NORMAL = 1;

    private final FileStorageService fileStorageService;
    private final FileResourceMapper fileResourceMapper;
    private final AiOpsExportJobMapper exportJobMapper;
    private final TransactionTemplate transactionTemplate;

    public Long saveAndComplete(
            AiOpsExportJob job,
            String processingToken,
            OpsAiGeneratedArtifact artifact
    ) {
        byte[] bytes = artifact.bytes();
        String sha256 = sha256(bytes);

        StoredFile storedFile = fileStorageService.store(
                bytes,
                artifact.originalName(),
                artifact.extension(),
                artifact.mimeType(),
                FILE_BIZ_TYPE_OTHER,
                UPLOADER_TYPE_ADMIN,
                job.getAdminId(),
                sha256
        );

        try {
            Long fileId = transactionTemplate.execute(
                    status -> persistInTransaction(
                            job,
                            processingToken,
                            artifact,
                            storedFile,
                            sha256
                    )
            );

            if (fileId == null) {
                throw new BusinessException(
                        OpsAiErrorCode.EXPORT_FILE_SAVE_FAILED
                );
            }
            return fileId;
        } catch (RuntimeException exception) {
            fileStorageService.deleteQuietly(storedFile);
            throw exception;
        }
    }

    private Long persistInTransaction(
            AiOpsExportJob job,
            String processingToken,
            OpsAiGeneratedArtifact artifact,
            StoredFile storedFile,
            String sha256
    ) {
        LocalDateTime now = LocalDateTime.now();

        FileResource file = new FileResource();
        file.setFileKey(storedFile.getFileKey());
        file.setOriginalName(artifact.originalName());
        file.setFileExt(artifact.extension());
        file.setFileSha256(sha256);
        file.setStorageType(storedFile.getStorageType());
        file.setBucketName(storedFile.getBucketName());
        file.setFileUrl(null);
        file.setFilePath(storedFile.getFilePath());
        file.setMimeType(artifact.mimeType());
        file.setFileSize((long) artifact.bytes().length);
        file.setBizType(FILE_BIZ_TYPE_OTHER);
        file.setUploaderId(job.getAdminId());
        file.setUploaderType(UPLOADER_TYPE_ADMIN);
        file.setAccessLevel(ACCESS_LEVEL_PRIVATE);
        file.setBindStatus(BIND_STATUS_BOUND);
        file.setExpireTime(null);
        file.setFileStatus(FILE_STATUS_NORMAL);
        file.setCreateTime(now);
        file.setUpdateTime(now);
        file.setCreateUser(job.getAdminId());
        file.setUpdateUser(job.getAdminId());
        file.setDeleted(0L);

        int fileRows = fileResourceMapper.insert(file);
        if (fileRows != 1 || file.getId() == null) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_FILE_SAVE_FAILED
            );
        }

        int jobRows = exportJobMapper.markSuccess(
                job.getId(),
                processingToken,
                file.getId(),
                job.getAdminId(),
                now
        );

        if (jobRows != 1) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_JOB_CONCURRENT_CHANGED
            );
        }

        return file.getId();
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(bytes)
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "导出文件摘要生成失败"
            );
        }
    }
}
