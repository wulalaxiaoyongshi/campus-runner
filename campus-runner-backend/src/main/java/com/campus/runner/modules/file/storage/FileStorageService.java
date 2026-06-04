package com.campus.runner.modules.file.storage;

import com.campus.runner.modules.file.entity.FileResource;
import org.springframework.core.io.Resource;

/**
 * 文件存储服务接口。
 *
 * 设计目的：
 * 1. 当前第一版使用本地磁盘。
 * 2. 后续接入 OSS/COS/MinIO 时，只需要新增实现类。
 * 3. 业务 Service 不关心底层存储细节。
 */
public interface FileStorageService {

    /**
     * 存储文件。
     *
     * @param bytes 文件字节数组
     * @param originalName 原始文件名
     * @param fileExt 文件扩展名
     * @param mimeType MIME 类型
     * @param bizType 业务类型
     * @param uploaderType 上传人类型
     * @param uploaderId 上传人 ID
     * @param sha256 文件 SHA-256
     * @return 存储结果
     */
    StoredFile store(byte[] bytes,
                     String originalName,
                     String fileExt,
                     String mimeType,
                     Integer bizType,
                     Integer uploaderType,
                     Long uploaderId,
                     String sha256);

    /**
     * 加载文件资源。
     *
     * @param fileResource 文件资源记录
     * @return Spring Resource
     */
    Resource load(FileResource fileResource);

    /**
     * 安静删除文件。
     *
     * 业务说明：
     * 数据库插入失败时，用于删除已经写入磁盘的文件。
     *
     * @param storedFile 存储结果
     */
    void deleteQuietly(StoredFile storedFile);
}