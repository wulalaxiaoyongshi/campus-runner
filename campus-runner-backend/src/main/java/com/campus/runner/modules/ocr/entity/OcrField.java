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
 * OCR 字段识别结果实体。
 *
 * 对应数据库表：ocr_field。
 *
 * 业务说明：
 * 1. 一个 OCR 任务会识别出多个字段。
 * 2. 例如学生证 OCR 会识别姓名、学号、学院等字段。
 * 3. 取件码 OCR 会识别取件码、快递公司、手机号后四位等字段。
 * 4. 后台人工复核时，可以写入 correctedValue。
 */
@Data
@TableName("ocr_field")
public class OcrField implements Serializable {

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
     * 字段名，例如 studentName / studentNo / pickupCode。
     */
    private String fieldName;

    /**
     * 字段中文名，例如 姓名 / 学号 / 取件码。
     */
    private String fieldLabel;

    /**
     * OCR 原始识别值。
     */
    private String rawValue;

    /**
     * 脱敏后的展示值。
     */
    private String maskedValue;

    /**
     * 人工修正后的值。
     */
    private String correctedValue;

    /**
     * 字段置信度，0~1。
     */
    private BigDecimal confidence;

    /**
     * 识别框坐标 JSON。
     */
    private String boundingBoxJson;

    /**
     * 字段状态：
     * EXTRACTED / MISSING / AMBIGUOUS / INVALID / CONFIRMED。
     */
    private String fieldStatus;

    /**
     * 候选识别结果 JSON。
     */
    private String candidatesJson;

    /**
     * 是否已确认：0否，1是。
     */
    private Integer verified;

    /**
     * 排序号。
     */
    private Integer sortNo;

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