package com.campus.runner.modules.order.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.RunnerOrderHallPageQueryDTO;
import com.campus.runner.modules.order.service.AppRunnerOrderService;
import com.campus.runner.modules.order.vo.RunnerOrderHallVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/runner/order-hall")
public class AppRunnerOrderHallController {

    private final AppRunnerOrderService appRunnerOrderService;

    @GetMapping
    public Result<PageResult<RunnerOrderHallVO>> pageOrderHall(
            @Valid RunnerOrderHallPageQueryDTO queryDTO) {

        return Result.success(
                appRunnerOrderService.pageOrderHall(queryDTO)
        );
    }
}