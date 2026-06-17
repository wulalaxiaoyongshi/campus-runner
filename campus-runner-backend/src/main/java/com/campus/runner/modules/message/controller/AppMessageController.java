package com.campus.runner.modules.message.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.message.dto.AppMessagePageQueryDTO;
import com.campus.runner.modules.message.service.AppMessageService;
import com.campus.runner.modules.message.vo.AppMessageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序端站内消息接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/messages")
public class AppMessageController {

    private final AppMessageService appMessageService;

    /**
     * 分页查询当前用户的站内消息。
     *
     * GET /app-api/v1/messages
     */
    @GetMapping
    public Result<PageResult<AppMessageVO>> pageMyMessages(
            @Valid AppMessagePageQueryDTO queryDTO) {

        return Result.success(
                appMessageService.pageMyMessages(queryDTO)
        );
    }

    /**
     * 标记当前用户的一条消息为已读。
     *
     * PATCH /app-api/v1/messages/{messageId}/read
     */
    @PatchMapping("/{messageId}/read")
    public Result<Boolean> markMessageRead(
            @PathVariable
            @Positive(message = "消息ID必须大于0")
            Long messageId) {

        return Result.success(
                appMessageService.markMessageRead(
                        messageId
                )
        );
    }

    /**
     * 将当前用户的全部未读消息标记为已读。
     *
     * PATCH /app-api/v1/messages/read-all
     */
    @PatchMapping("/read-all")
    public Result<Boolean> markAllMessagesRead() {

        return Result.success(
                appMessageService.markAllMessagesRead()
        );
    }
}