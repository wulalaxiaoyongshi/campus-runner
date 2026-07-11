package com.campus.runner.modules.realtime.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.realtime.dto.WebSocketTicketRequest;
import com.campus.runner.modules.realtime.service.RealtimeWebSocketTicketService;
import com.campus.runner.modules.realtime.vo.WebSocketTicketVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端 WebSocket ticket 接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/realtime")
public class AppRealtimeTicketController {

    private final RealtimeWebSocketTicketService
            realtimeWebSocketTicketService;

    /**
     * 签发 App 端 WebSocket 一次性凭证。
     *
     * POST /app-api/v1/realtime/ws-tickets
     */
    @PostMapping("/ws-tickets")
    public Result<WebSocketTicketVO> createAppTicket(
            @Valid @RequestBody
            WebSocketTicketRequest request) {

        return Result.success(
                realtimeWebSocketTicketService
                        .createAppTicket(request)
        );
    }
}