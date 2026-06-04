package com.campus.runner.modules.file.storage;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 文件存储结果。
 *
 * 作用：
 * StorageService 负责把文件写入存储介质，
 * 然后返回数据库需要保存的存储信息。
 */
@Data
@AllArgsConstructor
public class StoredFile {

    /**
     * 文件存储 key。
     */
    private String fileKey;

    /**
     * 文件绝对路径或对象存储路径。
     */
    private String filePath;

    /**
     * 文件访问 URL。
     *
     * 私有文件可为空。
     */
    private String fileUrl;

    /**
     * 桶名称。
     *
     * 本地存储为空。
     */
    private String bucketName;

    /**
     * 存储类型。
     */
    private Integer storageType;
}