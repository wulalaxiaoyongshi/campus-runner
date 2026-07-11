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
 * P09 风险名单实体。
 *
 * 对应表：risk_blacklist
 */
@Data
@TableName("risk_blacklist")
public class RiskBlacklist implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String blacklistNo;

    /**
     * 主体类型：1用户，2跑腿员，3设备，4手机号。
     */
    private Integer subjectType;

    /**
     * 主体ID：用户/跑腿员时可填。
     */
    private Long subjectId;

    /**
     * 主体值：用户ID、跑腿员ID、设备指纹、手机号等。
     */
    private String subjectValue;

    private Long userId;

    private Long runnerId;

    private String deviceFingerprint;

    private String phone;

    /**
     * 名单等级：1提醒，2限制，3封禁。
     */
    private Integer blacklistLevel;

    /**
     * 状态：1生效中，2已过期，3已移除。
     */
    private Integer blacklistStatus;

    private String reasonType;

    private String reasonText;

    /**
     * 来源：1后台添加，2系统规则，3风控案件。
     */
    private Integer sourceType;

    private Long sourceCaseId;

    private Long sourceEventId;

    private LocalDateTime effectiveTime;

    private LocalDateTime expireTime;

    private Long removeUser;

    private LocalDateTime removeTime;

    private String removeReason;

    /**
     * 生效唯一键。
     *
     * 例如：
     * USER:1001
     * DEVICE:xxxx
     * PHONE:138xxxx
     */
    private String activeKey;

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