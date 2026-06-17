package com.campus.runner.modules.message.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.message.dto.AppMessagePageQueryDTO;
import com.campus.runner.modules.message.vo.AppMessageVO;

/**
 * 小程序端站内消息服务。
 */
public interface AppMessageService {

    /**
     * 分页查询当前登录用户的消息。
     */
    PageResult<AppMessageVO> pageMyMessages(
            AppMessagePageQueryDTO queryDTO
    );

    /**
     * 将当前用户的一条消息标记为已读。
     *
     * 重复标记已读仍然返回成功。
     */
    Boolean markMessageRead(Long messageId);

    /**
     * 将当前用户全部未读消息标记为已读。
     *
     * 当前没有未读消息时仍然返回成功。
     */
    Boolean markAllMessagesRead();
}