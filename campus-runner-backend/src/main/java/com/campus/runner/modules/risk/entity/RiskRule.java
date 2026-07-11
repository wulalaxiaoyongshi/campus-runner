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
 * P09 风控规则实体。
 *
 * 对应表：risk_rule
 */
@Data
@TableName("risk_rule")
public class RiskRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String ruleCode;

    private String ruleName;

    /**
     * 规则分类：ORDER、PAYMENT、DEVICE、ACCOUNT、COMPLAINT。
     */
    private String ruleCategory;

    /**
     * 触发事件类型。
     */
    private String triggerEventType;

    /**
     * 风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;

    /**
     * 风险分值：0-100。
     */
    private Integer riskScore;

    /**
     * 规则状态：0未启用，1启用，2停用。
     */
    private Integer ruleStatus;

    /**
     * 规则条件 JSON。
     *
     * MySQL json 字段这里用 String 接收。
     */
    private String conditionJson;

    /**
     * 规则动作 JSON。
     */
    private String actionJson;

    /**
     * 是否自动创建案件：0否，1是。
     */
    private Integer autoCreateCase;

    /**
     * 案件优先级：1低，2中，3高，4紧急。
     */
    private Integer casePriority;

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