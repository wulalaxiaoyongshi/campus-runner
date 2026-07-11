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
 * 价格报价实体。
 *
 * 对应数据库表：price_quote。
 *
 * 业务含义：
 * 用户正式创建订单前，先让后端根据定价规则算出一份报价。
 * 这份报价有有效期，例如 10 分钟。
 *
 * 为什么需要报价表：
 * 1. 防止前端篡改金额。
 * 2. 保留当时命中的规则快照。
 * 3. 后台改规则后，历史报价和历史订单不受影响。
 * 4. 创建订单时可以校验 quoteId，保证订单金额来自后端。
 */
@Data
@TableName("price_quote")
public class PriceQuote implements Serializable {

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
     * 报价编号。
     */
    private String quoteNo;

    /**
     * 客户端幂等请求 ID。
     */
    private String requestId;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 智能下单草稿 ID。
     *
     * P15 自然语言智能下单会用到。
     * P06 当前阶段可以为空。
     */
    private Long orderDraftId;

    /**
     * 分类 ID。
     */
    private Long categoryId;

    /**
     * 取件地点 ID。
     */
    private Long pickupLocationId;

    /**
     * 送达地点 ID。
     */
    private Long deliveryLocationId;

    /**
     * 距离，单位米。
     */
    private Integer distanceMeters;

    /**
     * 重量，单位 kg。
     */
    private BigDecimal weightKg;

    /**
     * 基础金额。
     */
    private BigDecimal baseAmount;

    /**
     * 最终报价金额。
     */
    private BigDecimal totalAmount;

    /**
     * 币种。
     */
    private String currency;

    /**
     * 报价状态：
     * 1有效，2已过期，3已使用，4已取消。
     */
    private Integer status;

    /**
     * 规则版本快照。
     */
    private String ruleVersion;

    /**
     * 报价入参快照 JSON。
     */
    private String inputSnapshotJson;

    /**
     * 命中规则快照 JSON。
     */
    private String ruleSnapshotJson;

    /**
     * 过期时间。
     */
    private LocalDateTime expiresAt;

    /**
     * 使用该报价创建的订单 ID。
     */
    private Long usedOrderId;

    /**
     * 乐观锁版本号。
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

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}