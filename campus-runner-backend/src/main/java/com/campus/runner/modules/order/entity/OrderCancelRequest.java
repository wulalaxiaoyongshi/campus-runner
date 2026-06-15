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
import java.time.LocalDateTime;

/**
 * 订单取消申请实体。
 *
 * 对应数据库表：order_cancel_request。
 */
@Data
@TableName("order_cancel_request")
public class OrderCancelRequest implements Serializable {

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
     * 取消申请单号。
     */
    private String cancelNo;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 申请人类型：1用户，2跑腿员，3管理员。
     */
    private Integer requesterType;

    /**
     * 申请人 ID。
     */
    private Long requesterId;

    /**
     * 取消原因类型。
     */
    private Integer cancelReasonType;

    /**
     * 取消原因。
     */
    private String cancelReason;

    /**
     * 取消申请状态：0待处理，1已同意，2已拒绝，3已撤销。
     */
    private Integer cancelStatus;

    /**
     * 处理管理员 ID。
     */
    private Long handleUser;

    /**
     * 处理时间。
     */
    private LocalDateTime handleTime;

    /**
     * 处理结果说明。
     */
    private String handleResult;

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