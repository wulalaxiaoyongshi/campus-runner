package com.campus.runner.modules.risk.entity;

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
 * P09 风险事件实体。
 *
 * 对应表：risk_event
 */
@Data
@TableName("risk_event")
public class RiskEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String eventNo;

    private String eventType;

    private String eventName;

    /**
     * 风险主体类型：1用户，2跑腿员，3设备，4订单。
     */
    private Integer subjectType;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private Long paymentId;

    private Long refundId;

    private Long complaintId;

    private String deviceFingerprint;

    private String clientIp;

    /**
     * 风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;

    /**
     * 风险分值：0-100。
     */
    private Integer riskScore;

    private Long ruleId;

    private String ruleCode;

    private String ruleName;

    /**
     * 事件状态：0待处理，1已处理，2已忽略，3已生成案件。
     */
    private Integer eventStatus;

    private Long caseId;

    private String eventContent;

    /**
     * 证据 JSON。
     */
    private String evidenceJson;

    private LocalDateTime occurTime;

    private LocalDateTime processTime;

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