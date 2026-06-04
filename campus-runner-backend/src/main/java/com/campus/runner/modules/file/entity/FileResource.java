package com.campus.runner.modules.file.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文件资源实体。
 *
 * 对应数据库表：file_resource。
 *
 * 业务说明：
 * 1. App 上传文件后，会在该表生成一条资源记录。
 * 2. 本地磁盘第一版 storage_type = 1。
 * 3. 敏感文件不直接公开 file_url，统一走 preview 接口做鉴权。
 */
@Data
@TableName("file_resource")
public class FileResource implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 文件存储 key 或相对路径。
     *
     * 本地磁盘示例：
     * app/2026/05/23/xxx.jpg
     */
    private String fileKey;

    /**
     * 原始文件名。
     */
    private String originalName;

    /**
     * 文件扩展名。
     */
    private String fileExt;

    /**
     * 文件 SHA-256 摘要。
     */
    private String fileSha256;

    /**
     * 存储类型：
     * 1 本地磁盘
     * 2 阿里云 OSS
     * 3 腾讯云 COS
     * 4 MinIO
     */
    private Integer storageType;

    /**
     * 对象存储桶名称。
     *
     * 本地磁盘可为空。
     */
    private String bucketName;

    /**
     * 文件访问 URL。
     *
     * 敏感文件不建议直接公开 URL。
     */
    private String fileUrl;

    /**
     * 本地绝对路径或对象存储路径。
     */
    private String filePath;

    /**
     * 文件 MIME 类型。
     */
    private String mimeType;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;

    /**
     * 业务类型：
     * 1 学生证照片
     * 2 投诉证据
     * 3 取件凭证
     * 4 送达凭证
     * 5 其他
     */
    private Integer bizType;

    /**
     * 上传人 ID。
     */
    private Long uploaderId;

    /**
     * 上传人类型：
     * 1 小程序用户
     * 2 管理员
     */
    private Integer uploaderType;

    /**
     * 访问级别：
     * 1 私有
     * 2 公开
     */
    private Integer accessLevel;

    /**
     * 绑定状态：
     * 0 未绑定业务
     * 1 已绑定业务
     */
    private Integer bindStatus;

    /**
     * 临时文件过期时间。
     */
    private LocalDateTime expireTime;

    /**
     * 文件状态：
     * 0 禁用
     * 1 正常
     */
    private Integer fileStatus;

    /**
     * 创建时间。
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除：
     * 0 未删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}