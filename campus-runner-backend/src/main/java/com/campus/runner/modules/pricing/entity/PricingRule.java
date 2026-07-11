package com.campus.runner.modules.pricing.entity;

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
 * 定价规则实体。

 * 对应数据库表：pricing_rule。

 * 业含义：
 * 后台管理员配置不同场景下的价格规则。
 * 例如：
 * 1. 基础跑腿费 3 元。
 * 2. 超过 1 公里后，每公里加 1 元。
 * 3. 夜间订单加 2 元。
 * 4. 外卖类订单加 1 元。
 *
 * 企业级注意：
 * 1. 金额必须使用 BigDecimal，不能使用 double。
 * 2. conditionJson 是受控 JSON 规则树，后端只解释允许字段。
 * 3. 禁止把 SpEL、JavaScript、SQL 存进数据库后执行。
 * 4. 修改、启用、禁用时要使用 version 做乐观锁。
 */
@Data
@TableName("pricing_rule")
public class PricingRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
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
     * 规则类型：
     * 1基础价，2距离加价，3时间加价，4重量加价，5分类加价，6优惠。
     */
    private Integer ruleType;

    /**
     * 优先级。
     *
     * 数值越小越先执行。
     */
    private Integer priority;

    /**
     * 条件 JSON。
     *
     * 第一版按字符串保存，Service 层用 Jackson 解析。
     */
    private String conditionJson;

    /**
     * 计算方式：
     * 1固定金额，2每公里，3每公斤，4百分比。
     */
    private Integer calculationType;

    /**
     * 计算值。
     */
    private BigDecimal calculationValue;

    /**
     * 本规则生效后的最低金额限制。
     */
    private BigDecimal minAmount;

    /**
     * 本规则生效后的最高金额限制。
     */
    private BigDecimal maxAmount;

    /**
     * 是否启用：0禁用，1启用。
     */
    private Integer enabled;

    /**
     * 生效开始时间。
     */
    private LocalDateTime effectiveStartTime;

    /**
     * 生效结束时间。
     */
    private LocalDateTime effectiveEndTime;

    /**
     * 规则说明。
     */
    private String description;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    /**
     * 创建时间。
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除字段。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}