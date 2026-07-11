package com.campus.runner.modules.eta.entity;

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
 * ETA 预测记录实体。
 *
 * 对应表：eta_prediction。
 *
 * 业务含义：
 * 每一次 ETA 估算都可以保存一条记录。
 *
 * 场景包括：
 * 1. 用户下单前估算 ETA。
 * 2. 订单创建后生成初始 ETA。
 * 3. 跑腿员接单后重新计算 ETA。
 * 4. 跑腿员位置变化后重新计算 ETA。
 * 5. 订单完成后回填实际送达时间和误差。
 */
@Data
@TableName("eta_prediction")
public class EtaPrediction implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * ETA 预测编号。
     */
    private String predictionNo;

    /**
     * 请求 ID，用于幂等。
     */
    private String requestId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 跑腿员 ID。
     */
    private Long runnerId;

    /**
     * 订单 ID。
     *
     * 下单前估算时为空。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 订单分类 ID。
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
     * 取件详细地址。
     */
    private String pickupAddressDetail;

    /**
     * 送达详细地址。
     */
    private String deliveryAddressDetail;

    /**
     * 物品重量 kg。
     */
    private BigDecimal itemWeightKg;

    /**
     * 计划开始时间。
     */
    private LocalDateTime plannedStartTime;

    /**
     * 订单状态快照。
     */
    private Integer orderStatus;

    /**
     * 触发类型：
     * PRE_ORDER 下单前
     * ORDER_CREATED 订单创建
     * ORDER_ACCEPTED 接单
     * PICKED_UP 已取件
     * LOCATION_UPDATED 位置变化
     * MANUAL 手动
     */
    private String triggerType;

    /**
     * 预计距离，单位米。
     */
    private Integer distanceMeters;

    /**
     * 预计取件分钟数。
     */
    private Integer pickupMinutes;

    /**
     * 预计配送分钟数。
     */
    private Integer deliveryMinutes;

    /**
     * 预计总分钟数。
     */
    private Integer totalMinutes;

    /**
     * 置信区间低值分钟。
     */
    private Integer confidenceLowMinutes;

    /**
     * 置信区间高值分钟。
     */
    private Integer confidenceHighMinutes;

    /**
     * 预计取件时间。
     */
    private LocalDateTime predictedPickupAt;

    /**
     * 预计送达时间。
     */
    private LocalDateTime predictedDeliveryAt;

    /**
     * 实际送达时间。
     */
    private LocalDateTime actualDeliveryAt;

    /**
     * 绝对误差分钟数。
     */
    private BigDecimal absoluteErrorMinutes;

    /**
     * 模型模式。
     */
    private String modelMode;

    /**
     * 模型版本。
     */
    private String modelVersion;

    /**
     * 影响因子 JSON。
     *
     * 第一版用 String 映射 MySQL JSON 字段。
     */
    private String factorsJson;

    /**
     * 输入快照 JSON。
     */
    private String inputSnapshotJson;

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
     * 逻辑删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}