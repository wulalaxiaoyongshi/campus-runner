package com.campus.runner.modules.file.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件存储类型枚举。
 */
@Getter
@AllArgsConstructor
public enum FileStorageTypeEnum {

    LOCAL(1, "本地磁盘"),
    ALIYUN_OSS(2, "阿里云 OSS"),
    TENCENT_COS(3, "腾讯云 COS"),
    MINIO(4, "MinIO");

    private final Integer code;
    private final String desc;
}