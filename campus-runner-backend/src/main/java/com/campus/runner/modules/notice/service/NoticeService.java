package com.campus.runner.modules.notice.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.notice.dto.AdminNoticeCreateRequest;
import com.campus.runner.modules.notice.dto.AdminNoticePageQueryDTO;
import com.campus.runner.modules.notice.dto.AdminNoticeUpdateRequest;
import com.campus.runner.modules.notice.dto.AppNoticePageQueryDTO;
import com.campus.runner.modules.notice.vo.AdminNoticeDetailVO;
import com.campus.runner.modules.notice.vo.AdminNoticePageVO;
import com.campus.runner.modules.notice.vo.AppNoticeDetailVO;
import com.campus.runner.modules.notice.vo.AppNoticePageVO;

/**
 * 公告业务接口。
 */
public interface NoticeService {

    /**
     * 后台分页查询公告。
     */
    PageResult<AdminNoticePageVO> pageAdminNotices(AdminNoticePageQueryDTO queryDTO);

    /**
     * 后台新增公告。
     */
    AdminNoticeDetailVO createNotice(AdminNoticeCreateRequest request);

    /**
     * 后台修改公告。
     */
    AdminNoticeDetailVO updateNotice(Long noticeId, AdminNoticeUpdateRequest request);

    /**
     * 后台删除公告。
     */
    Boolean deleteNotice(Long noticeId);

    /**
     * 后台发布公告。
     */
    Boolean publishNotice(Long noticeId);

    /**
     * 后台下线公告。
     */
    Boolean offlineNotice(Long noticeId);

    /**
     * 小程序分页查询已发布公告。
     */
    PageResult<AppNoticePageVO> pageAppNotices(AppNoticePageQueryDTO queryDTO);

    /**
     * 小程序查询公告详情。
     */
    AppNoticeDetailVO getAppNoticeDetail(Long noticeId);
}