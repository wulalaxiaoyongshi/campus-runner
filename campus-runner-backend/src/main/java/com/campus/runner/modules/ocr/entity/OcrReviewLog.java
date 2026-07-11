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
import java.time.LocalDateTime;

/**
 * OCR 人工复核日志实体。
 *
 * 对应数据库表：ocr_review_log。
 *
 * 业务说明：
 * 1. 后台管理员人工复核 OCR 结果时写入该表。
 * 2. 记录复核前状态、复核后状态、修正字段、备注。
 * 3. requestId 用于防止管理员重复提交。
 */
@Data
@TableName("ocr_review_log")
public class OcrReviewLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * OCR任务ID。
     */
    private Long jobId;

    /**
     * 人工复核幂等请求ID。
     */
    private String requestId;

    /**
     * 复核管理员ID。
     */
    private Long reviewAdminId;

    /**
     * 复核决定：APPROVE / REJECT。
     */
    private String decision;

    /**
     * 复核前任务状态。
     */
    private String beforeStatus;

    /**
     * 复核后任务状态。
     */
    private String afterStatus;

    /**
     * 人工修正字段 JSON。
     */
    private String correctedFieldsJson;

    /**
     * 复核备注。
     */
    private String remark;

    /**
     * 复核时 OCR 任务版本号快照。
     */
    private Integer jobVersion;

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