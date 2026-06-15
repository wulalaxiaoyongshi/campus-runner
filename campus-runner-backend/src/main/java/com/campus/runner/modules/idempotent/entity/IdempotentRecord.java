package com.campus.runner.modules.idempotent.entity;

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
 * 通用幂等记录实体。
 *
 * 对应数据库表：idempotent_record。
 */
@Data
@TableName("idempotent_record")
public class IdempotentRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 幂等键。
     */
    private String idempotentKey;

    /**
     * 业务类型。
     */
    private Integer bizType;

    /**
     * 业务 ID。
     */
    private Long bizId;

    /**
     * 业务编号。
     */
    private String bizNo;

    /**
     * 请求参数摘要。
     */
    private String requestHash;

    /**
     * 首次请求响应结果。
     */
    private String responseBody;

    /**
     * 处理状态：0处理中，1处理成功，2处理失败。
     */
    private Integer processStatus;

    /**
     * 过期时间。
     */
    private LocalDateTime expireTime;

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