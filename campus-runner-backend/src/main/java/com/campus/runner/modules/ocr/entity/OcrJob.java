package com.campus.runner.modules.ocr.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OCR 识别任务主表实体。
 *
 * 对应数据库表：ocr_job。
 *
 * 业务说明：
 * 1. 小程序用户上传文件后，可以基于 fileId 创建 OCR 任务。
 * 2. 任务状态由 PENDING -> PROCESSING -> SUCCESS / FAILED / MANUAL_REVIEW 流转。
 * 3. 后台管理员可以对 MANUAL_REVIEW 状态的任务进行人工复核。
 * 4. 失败任务可以由用户 retry，也可以由后台 reprocess。
 */
@Data
@TableName("ocr_job")
public class OcrJob implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校ID。
     */
    private Long schoolId;

    /**
     * 校区ID。
     */
    private Long campusId;

    /**
     * OCR任务编号。
     */
    private String jobNo;

    /**
     * 创建任务幂等请求ID。
     */
    private String requestId;

    /**
     * OCR类型：
     * STUDENT_CARD / PICKUP_CODE / EXPRESS_WAYBILL / DELIVERY_PROOF / GENERAL_TEXT。
     */
    private String ocrType;

    /**
     * 业务类型：
     * RUNNER_APPLICATION / ORDER_PICKUP / ORDER_DELIVERY / COMPLAINT / OTHER。
     */
    private String businessType;

    /**
     * 业务ID。
     */
    private Long businessId;

    /**
     * 文件ID，对应 file_resource.id。
     */
    private Long fileId;

    /**
     * 文件 SHA-256 快照。
     */
    private String fileSha256;

    /**
     * 是否检测到重复文件：0否，1是。
     */
    private Integer duplicateFileDetected;

    /**
     * 提交人ID。
     */
    private Long submitUserId;

    /**
     * 提交人类型：1小程序用户，2管理员。
     */
    private Integer submitUserType;

    /**
     * 任务状态：
     * PENDING / PROCESSING / SUCCESS / FAILED / MANUAL_REVIEW / REJECTED。
     */
    private String jobStatus;

    /**
     * 识别质量分，0~1。
     */
    private BigDecimal qualityScore;

    /**
     * 质量问题 JSON。
     *
     * 第一版用 String 承接 MySQL JSON 字段，避免额外写 TypeHandler。
     */
    private String qualityIssuesJson;

    /**
     * 风险标签 JSON。
     */
    private String riskLabelsJson;

    /**
     * OCR 服务提供方，例如 mock/tencent/aliyun。
     */
    private String provider;

    /**
     * 第三方 OCR 请求ID。
     */
    private String providerRequestId;

    /**
     * 第三方 OCR 原始响应 JSON。
     */
    private String providerRawResponse;

    /**
     * 重试次数。
     */
    private Integer retryCount;

    /**
     * 最大重试次数。
     */
    private Integer maxRetryCount;

    /**
     * 下次可重试时间。
     */
    private LocalDateTime nextRetryTime;

    /**
     * 失败错误码。
     */
    private String errorCode;

    /**
     * 失败错误信息。
     */
    private String errorMessage;

    /**
     * 开始识别时间。
     */
    private LocalDateTime startTime;

    /**
     * 识别完成时间。
     */
    private LocalDateTime finishTime;

    /**
     * 最后复核管理员ID。
     */
    private Long reviewAdminId;

    /**
     * 最后复核时间。
     */
    private LocalDateTime reviewTime;

    /**
     * 最后复核备注。
     */
    private String reviewRemark;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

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
     * 创建人ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除：0未删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}