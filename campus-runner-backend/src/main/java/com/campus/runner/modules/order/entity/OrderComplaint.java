package com.campus.runner.modules.order.entity;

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
 * 订单投诉实体。
 *
 * 对应数据库表：order_complaint。
 */
@Data
@TableName("order_complaint")
public class OrderComplaint implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 投诉编号。
     */
    private String complaintNo;

    private Long orderId;

    private String orderNo;

    /**
     * 发起投诉的用户 ID。
     */
    private Long userId;

    /**
     * 被投诉跑腿员 ID。
     */
    private Long runnerId;

    /**
     * 投诉类型：
     * 1 未送达
     * 2 送达超时
     * 3 物品丢失
     * 4 取错物品
     * 5 服务态度问题
     * 6 联系不上跑腿员
     * 7 其他
     */
    private Integer complaintType;

    private String complaintContent;

    /**
     * 投诉状态：
     * 0 待处理
     * 1 处理中
     * 2 已退款
     * 3 已结算
     * 4 已驳回
     * 5 已关闭
     */
    private Integer complaintStatus;

    private Long handleUser;

    private LocalDateTime handleTime;

    private String handleResult;

    /**
     * 投诉处理退款金额。
     */
    private BigDecimal refundAmount;

    /**
     * 跑腿员处罚金额。
     */
    private BigDecimal penaltyAmount;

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