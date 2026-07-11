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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * P09 设备上下文实体。
 *
 * 对应表：risk_device_context
 */
@Data
@TableName("risk_device_context")
public class RiskDeviceContext implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String contextNo;

    private String requestId;

    private Long userId;

    private String deviceFingerprint;

    private String deviceModel;

    private String systemVersion;

    private String appVersion;

    private String platform;

    private String networkType;

    private String clientIp;

    private BigDecimal latitude;

    private BigDecimal longitude;

    /**
     * 是否模拟器：0否，1是。
     */
    private Integer emulatorFlag;

    /**
     * 是否代理网络：0否，1是。
     */
    private Integer proxyFlag;

    /**
     * 是否越狱/root：0否，1是。
     */
    private Integer rootFlag;

    private Integer riskScore;

    /**
     * 设备风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;

    /**
     * 原始上报 JSON。
     */
    private String rawJson;

    private LocalDateTime reportTime;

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