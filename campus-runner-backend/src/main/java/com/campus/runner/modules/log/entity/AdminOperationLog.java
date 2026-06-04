package com.campus.runner.modules.log.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理员操作日志实体。
 *
 * 对应数据库表：admin_operation_log。
 */
@Data
@TableName("admin_operation_log")
public class AdminOperationLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long adminId;

    private String adminUsername;

    private String moduleName;

    private String operationType;

    private Long bizId;

    private String bizNo;

    private String requestMethod;

    private String requestUri;

    private String requestIp;

    private String requestParam;

    private String responseResult;

    private Integer successFlag;

    private String errorMsg;

    private String traceId;

    private LocalDateTime operationTime;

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