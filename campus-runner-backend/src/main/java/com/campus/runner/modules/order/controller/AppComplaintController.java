package com.campus.runner.modules.order.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AppComplaintCreateDTO;
import com.campus.runner.modules.order.service.AppComplaintService;
import com.campus.runner.modules.order.vo.AppComplaintVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序用户投诉接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/orders")
public class AppComplaintController {

    private final AppComplaintService appComplaintService;

    /**
     * 用户发起订单投诉。
     *
     * POST /app-api/v1/orders/{orderId}/complaints
     */
    @PostMapping("/{orderId}/complaints")
    public Result<AppComplaintVO> createComplaint(
            @PathVariable
            @Positive(message = "订单ID必须大于0")
            Long orderId,
            @Valid @RequestBody
            AppComplaintCreateDTO createDTO) {

        return Result.success(
                appComplaintService.createComplaint(
                        orderId,
                        createDTO
                )
        );
    }
}