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
 * P09 风控案件实体。
 *
 * 对应表：risk_case
 */
@Data
@TableName("risk_case")
public class RiskCase implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String caseNo;

    private Long sourceEventId;

    private String sourceEventNo;

    /**
     * 风险主体类型：1用户，2跑腿员，3设备，4订单。
     */
    private Integer subjectType;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private String deviceFingerprint;

    private String caseTitle;

    private String caseDesc;

    /**
     * 风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;

    private Integer riskScore;

    /**
     * 案件优先级：1低，2中，3高，4紧急。
     */
    private Integer casePriority;

    /**
     * 案件状态：0待分派，1待处理，2处理中，3已处理，4已驳回，5已关闭。
     */
    private Integer caseStatus;

    private Long assignedAdminId;

    private LocalDateTime assignedTime;

    private Long handleAdminId;

    private LocalDateTime handleTime;

    /**
     * 处理动作：IGNORE、WARN、LIMIT、BLACKLIST、UNLIMIT、CLOSE。
     */
    private String handleAction;

    private String handleResult;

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