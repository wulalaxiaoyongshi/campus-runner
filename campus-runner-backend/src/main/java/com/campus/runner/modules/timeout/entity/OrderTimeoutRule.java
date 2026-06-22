package com.campus.runner.modules.timeout.entity;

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
 * 订单超时规则实体。
 *
 * 对应表：order_timeout_rule
 *
 * 第一版默认规则：
 * WAIT_PAY_AUTO_CLOSE：待支付订单超过15分钟未支付，系统自动关闭。
 */
@Data
@TableName("order_timeout_rule")
public class OrderTimeoutRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 规则编码。
     */
    private String ruleCode;

    /**
     * 规则名称。
     */
    private String ruleName;

    /**
     * 触发订单状态。
     */
    private Integer triggerOrderStatus;

    /**
     * 触发支付状态。
     */
    private Integer triggerPayStatus;

    /**
     * 触发资金状态。
     */
    private Integer triggerFundStatus;

    /**
     * 超时时间，单位分钟。
     */
    private Integer timeoutMinutes;

    /**
     * 超时动作：1自动关闭订单，2仅告警，3仅记录任务。
     */
    private Integer timeoutAction;

    /**
     * 规则状态：0禁用，1启用。
     */
    private Integer ruleStatus;

    /**
     * RocketMQ Topic。
     */
    private String mqTopic;

    /**
     * RocketMQ Tag。
     */
    private String mqTag;

    /**
     * 最大重试次数。
     */
    private Integer maxRetryCount;

    private String remark;

    private Integer version;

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