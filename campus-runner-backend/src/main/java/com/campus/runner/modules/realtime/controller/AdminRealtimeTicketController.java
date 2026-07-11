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
 * Admin 端 WebSocket ticket 接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/realtime")
public class AdminRealtimeTicketController {

    private final RealtimeWebSocketTicketService
            realtimeWebSocketTicketService;

    /**
     * 签发 Admin 端 WebSocket 一次性凭证。
     *
     * POST /admin-api/v1/realtime/ws-tickets
     */
    @PostMapping("/ws-tickets")
    public Result<WebSocketTicketVO> createAdminTicket(
            @Valid @RequestBody
            WebSocketTicketRequest request) {

        return Result.success(
                realtimeWebSocketTicketService
                        .createAdminTicket(request)
        );
    }
}