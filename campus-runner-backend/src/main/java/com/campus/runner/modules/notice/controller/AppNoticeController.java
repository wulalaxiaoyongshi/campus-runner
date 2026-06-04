package com.campus.runner.modules.notice.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.notice.dto.AppNoticePageQueryDTO;
import com.campus.runner.modules.notice.service.NoticeService;
import com.campus.runner.modules.notice.vo.AppNoticeDetailVO;
import com.campus.runner.modules.notice.vo.AppNoticePageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序公告接口。
 *
 * 说明：
 * 1. 小程序只展示已发布公告。
 * 2. 草稿和已下线公告不可见。
 * 3. 第一版不强制登录。
 */
@Validated
@RestController
@RequestMapping("/app-api/v1/notices")
@RequiredArgsConstructor
public class AppNoticeController {

    private final NoticeService noticeService;

    /**
     * 查询公告列表。
     */
    @GetMapping
    public Result<PageResult<AppNoticePageVO>> pageNotices(@Valid AppNoticePageQueryDTO queryDTO) {
        return Result.success(noticeService.pageAppNotices(queryDTO));
    }

    /**
     * 查询公告详情。
     */
    @GetMapping("/{noticeId}")
    public Result<AppNoticeDetailVO> getNoticeDetail(
            @PathVariable @Positive(message = "公告ID必须大于0") Long noticeId) {
        return Result.success(noticeService.getAppNoticeDetail(noticeId));
    }
}