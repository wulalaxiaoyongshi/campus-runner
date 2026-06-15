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
public class RunnerOrderActionVO {

    private Long orderId;
    private String orderNo;

    private Long runnerId;

    private Integer orderStatus;
    private String orderStatusText;

    private Integer payStatus;
    private String payStatusText;

    private Integer fundStatus;
    private String fundStatusText;

    private LocalDateTime actionTime;

    private String actionDesc;
}