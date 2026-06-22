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
 * 业务告警主表实体。
 *
 * 对应表：business_alert
 *
 * 设计说明：
 * 1. 这张表保存“当前告警状态”。
 * 2. 处理过程不放在主表里，而是放到 alert_handle_record。
 * 3. 通过 school_id、campus_id 做数据范围隔离。
 * 4. 通过 version 乐观锁防止多人并发确认、解决同一个告警。
 */
@Data
@TableName("business_alert")
public class BusinessAlert implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;
    /**
     * 告警去重键。
     *
     * 用于防止同一个业务异常重复创建多条告警。
     *
     * 示例：
     * ORDER_TIMEOUT:ORDER:10001
     * WITHDRAW_PENDING:WITHDRAW:50001
     * AI_TOOL_ERROR:AI_SESSION:80001
     */
    private String alertKey;
    /**
     * 告警编号。
     */
    private String alertNo;

    /**
     * 告警标题。
     */
    private String alertTitle;

    /**
     * 告警内容。
     */
    private String alertContent;

    /**
     * 告警类型。
     */
    private Integer alertType;

    /**
     * 告警级别。
     */
    private Integer alertLevel;

    /**
     * 告警状态。
     */
    private Integer alertStatus;

    /**
     * 关联业务类型。
     */
    private String bizType;

    /**
     * 关联业务 ID。
     */
    private Long bizId;

    /**
     * 关联业务编号。
     */
    private String bizNo;

    private String sourceSystem;

    private String sourceModule;

    private String triggerRule;

    private LocalDateTime firstTriggerTime;

    private LocalDateTime lastTriggerTime;

    private Integer triggerCount;

    private Long acknowledgeUser;

    private LocalDateTime acknowledgeTime;

    private Long resolveUser;

    private LocalDateTime resolveTime;

    private String resolveRemark;

    /**
     * JSON 扩展字段。
     *
     * 第一版用 String 接收，避免引入额外 TypeHandler。
     */
    private String extraJson;

    /**
     * 乐观锁版本号。
     *
     * 注意：
     * 本项目当前使用手动 version = version + 1，
     * 暂不使用 MyBatis-Plus @Version 自动乐观锁。
     */
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除。
     *
     * 你的数据库表统一使用 bigint unsigned deleted。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}