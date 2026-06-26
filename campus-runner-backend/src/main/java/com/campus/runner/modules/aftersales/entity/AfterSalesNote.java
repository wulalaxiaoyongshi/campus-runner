package com.campus.runner.modules.aftersales.entity;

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
 * 售后备注实体。
 *
 * 对应表：after_sales_note
 *
 * 用途：
 * 1. 后台处理备注。
 * 2. 后台处理结论。
 * 3. 风险提示。
 *
 * 默认仅后台可见。
 */
@Data
@TableName("after_sales_note")
public class AfterSalesNote implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long caseId;

    private String caseNo;

    private Long adminId;

    /**
     * 备注类型：
     * 1普通备注，2处理结论，3风险提示。
     */
    private Integer noteType;

    /**
     * 可见性：
     * 0仅后台，1用户可见。
     */
    private Integer visibility;

    private String content;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}