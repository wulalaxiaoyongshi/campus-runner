package com.campus.runner.modules.dispatch.entity;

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
 * 跑腿员订单推荐实体。
 *
 * 对应表：runner_order_recommendation。
 */
@Data
@TableName("runner_order_recommendation")
public class RunnerOrderRecommendation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 推荐编号。
     */
    private String recommendationNo;

    /**
     * 跑腿员用户ID。
     */
    private Long runnerId;

    private Long orderId;

    private String orderNo;

    /**
     * 推荐得分。
     */
    private BigDecimal recommendScore;

    /**
     * 跑腿员到取件点距离。
     */
    private BigDecimal distanceMeters;

    /**
     * 推荐理由。
     */
    private String reasonText;

    /**
     * 推荐模型版本。
     */
    private String modelVersion;

    /**
     * 推荐状态：0有效，1已点击，2已忽略，3已接单，4已过期。
     */
    private Integer recommendStatus;

    /**
     * 推荐过期时间。
     */
    private LocalDateTime expireTime;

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