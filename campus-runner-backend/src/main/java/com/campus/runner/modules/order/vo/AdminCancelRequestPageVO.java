package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 后台订单取消申请分页结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminCancelRequestPageVO {

    private Long cancelRequestId;

    private Long schoolId;

    private Long campusId;

    private String cancelNo;

    private Long orderId;

    private String orderNo;

    private Integer requesterType;

    private String requesterTypeText;

    private Long requesterId;

    private Integer cancelReasonType;

    private String cancelReasonTypeText;

    private String cancelReason;

    private Integer cancelStatus;

    private String cancelStatusText;

    private Long handleUser;

    private LocalDateTime handleTime;

    private String handleResult;

    /**
     * 当前订单状态。
     *
     * 待处理申请正常情况下应当是平台处理中。
     */
    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private Long runnerId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}