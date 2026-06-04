package com.campus.runner.modules.notice.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.notice.dto.AdminNoticeCreateRequest;
import com.campus.runner.modules.notice.dto.AdminNoticePageQueryDTO;
import com.campus.runner.modules.notice.dto.AdminNoticeUpdateRequest;
import com.campus.runner.modules.notice.service.NoticeService;
import com.campus.runner.modules.notice.vo.AdminNoticeDetailVO;
import com.campus.runner.modules.notice.vo.AdminNoticePageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台公告管理接口。
 *
 * 技术点：
 * 1. Sa-Token 手动登录校验。
 * 2. Sa-Token 手动权限校验。
 * 3. Bean Validation 参数校验。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/notices")
@RequiredArgsConstructor
public class AdminNoticeController {

    private final NoticeService noticeService;

    /**
     * 查询公告列表。
     *
     * 权限码：
     * notice:list
     */
    @GetMapping
    public Result<PageResult<AdminNoticePageVO>> pageNotices(@Valid AdminNoticePageQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.NOTICE_LIST);

        return Result.success(noticeService.pageAdminNotices(queryDTO));
    }

    /**
     * 新增公告。
     *
     * 权限码：
     * notice:create
     */
    @PostMapping
    public Result<AdminNoticeDetailVO> createNotice(@Valid @RequestBody AdminNoticeCreateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.NOTICE_CREATE);

        return Result.success(noticeService.createNotice(request));
    }

    /**
     * 修改公告。
     *
     * 权限码：
     * notice:update
     */
    @PutMapping("/{noticeId}")
    public Result<AdminNoticeDetailVO> updateNotice(
            @PathVariable @Positive(message = "公告ID必须大于0") Long noticeId,
            @Valid @RequestBody AdminNoticeUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.NOTICE_UPDATE);

        return Result.success(noticeService.updateNotice(noticeId, request));
    }

    /**
     * 删除公告。
     *
     * 权限码：
     * notice:delete
     */
    @DeleteMapping("/{noticeId}")
    public Result<Boolean> deleteNotice(
            @PathVariable @Positive(message = "公告ID必须大于0") Long noticeId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.NOTICE_DELETE);

        return Result.success(noticeService.deleteNotice(noticeId));
    }

    /**
     * 发布公告。
     *
     * 权限码：
     * notice:publish
     */
    @PostMapping("/{noticeId}/publish")
    public Result<Boolean> publishNotice(
            @PathVariable @Positive(message = "公告ID必须大于0") Long noticeId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.NOTICE_PUBLISH);

        return Result.success(noticeService.publishNotice(noticeId));
    }

    /**
     * 下线公告。
     *
     * 权限码：
     * notice:offline
     */
    @PostMapping("/{noticeId}/offline")
    public Result<Boolean> offlineNotice(
            @PathVariable @Positive(message = "公告ID必须大于0") Long noticeId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.NOTICE_OFFLINE);

        return Result.success(noticeService.offlineNotice(noticeId));
    }
}