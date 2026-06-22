package com.campus.runner.modules.monitor.entity;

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
 * 告警处理记录实体。
 *
 * 对应表：alert_handle_record
 *
 * 设计说明：
 * 1. 这张表是追加表。
 * 2. 每次确认、解决、忽略、重新打开都插入一条记录。
 * 3. 不修改历史处理记录，方便审计追踪。
 */
@Data
@TableName("alert_handle_record")
public class AlertHandleRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long alertId;

    private String alertNo;

    /**
     * 处理类型：1确认，2解决，3忽略，4重新打开。
     */
    private Integer handleType;

    private Integer beforeStatus;

    private Integer afterStatus;

    private Long handleUser;

    private String handleUsername;

    private String handleRemark;

    /**
     * 本次处理幂等请求 ID。
     */
    private String requestId;

    private String requestIp;

    private String traceId;

    private LocalDateTime handleTime;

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