package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunnerCancelRequestVO {

    private Long cancelRequestId;
    private String cancelNo;

    private Long orderId;
    private String orderNo;

    private Long runnerId;

    private Integer cancelStatus;
    private String cancelStatusText;

    private Integer orderStatus;
    private String orderStatusText;

    private LocalDateTime createTime;
}