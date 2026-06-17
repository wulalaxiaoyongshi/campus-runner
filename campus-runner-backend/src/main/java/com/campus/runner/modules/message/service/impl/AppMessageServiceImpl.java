package com.campus.runner.modules.message.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.message.dto.AppMessagePageQueryDTO;
import com.campus.runner.modules.message.entity.NotifyMessage;
import com.campus.runner.modules.message.enums.NotifyBizTypeEnum;
import com.campus.runner.modules.message.enums.NotifyMessageTypeEnum;
import com.campus.runner.modules.message.enums.NotifyReadStatusEnum;
import com.campus.runner.modules.message.enums.NotifyReceiverTypeEnum;
import com.campus.runner.modules.message.mapper.NotifyMessageMapper;
import com.campus.runner.modules.message.service.AppMessageService;
import com.campus.runner.modules.message.vo.AppMessageVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序端站内消息服务实现。
 *
 * 本类独立负责：
 * 1. 获取当前 App 登录用户；
 * 2. 校验用户是否存在、是否启用；
 * 3. 查询当前用户自己的消息；
 * 4. 标记单条消息已读；
 * 5. 批量标记全部消息已读；
 * 6. 查询参数校验；
 * 7. 消息 VO 转换。
 *
 * 不调用订单、提现、投诉或用户模块的业务 Service。
 */
@Service
@RequiredArgsConstructor
public class AppMessageServiceImpl
        implements AppMessageService {

    /**
     * 逻辑未删除值。
     */
    private static final Long NOT_DELETED = 0L;

    /**
     * 小程序用户消息接收人类型。
     */
    private static final Integer APP_RECEIVER_TYPE =
            NotifyReceiverTypeEnum.APP_USER.getCode();

    private final NotifyMessageMapper notifyMessageMapper;

    private final SysUserMapper sysUserMapper;

    // =========================================================
    // 1. 查询我的消息
    // =========================================================

    /**
     * 分页查询当前用户的站内消息。
     */
    @Override
    @Transactional(readOnly = true)
    public PageResult<AppMessageVO> pageMyMessages(
            AppMessagePageQueryDTO queryDTO) {

        /*
         * 1. 从 App 登录态获取用户 ID。
         *
         * 接口不接收前端传入的 receiverId，
         * 防止用户查询其他人的消息。
         */
        Long userId = getCurrentAppUserId();

        /*
         * 2. 校验当前用户存在且处于启用状态。
         */
        getEnabledAppUser(userId);

        /*
         * 3. 规范化并校验查询参数。
         */
        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<NotifyMessage> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 4. 接收人 ID 和接收人类型必须同时匹配。
         *
         * 只根据 receiverId 查询是不安全的：
         * 小程序用户 ID 和管理员 ID 可能出现相同数值。
         */
        wrapper.eq(
                NotifyMessage::getReceiverId,
                userId
        );

        wrapper.eq(
                NotifyMessage::getReceiverType,
                APP_RECEIVER_TYPE
        );

        if (queryDTO.getReadStatus() != null) {
            wrapper.eq(
                    NotifyMessage::getReadStatus,
                    queryDTO.getReadStatus()
            );
        }

        /*
         * 5. 使用创建时间和主键双重倒序。
         *
         * 当多条消息在同一毫秒创建时，
         * 主键排序可以保证分页顺序稳定。
         */
        wrapper.orderByDesc(
                NotifyMessage::getCreateTime
        );

        wrapper.orderByDesc(
                NotifyMessage::getId
        );

        Page<NotifyMessage> page =
                notifyMessageMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AppMessageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAppMessageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 标记单条消息已读
    // =========================================================

    /**
     * 标记当前用户的一条消息为已读。
     *
     * 幂等行为：
     * 1. 未读消息第一次调用：更新为已读；
     * 2. 已读消息再次调用：直接返回成功；
     * 3. 并发调用：只有一个请求实际更新，其他请求返回成功。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean markMessageRead(Long messageId) {

        Long userId = getCurrentAppUserId();

        getEnabledAppUser(userId);

        validateMessageId(messageId);

        LocalDateTime now = LocalDateTime.now();

        /*
         * 先尝试执行原子条件更新。
         *
         * UPDATE 中已经包含：
         * id
         * receiver_id
         * receiver_type
         * read_status = 0
         * deleted = 0
         */
        int updateRows =
                notifyMessageMapper.markRead(
                        messageId,
                        userId,
                        APP_RECEIVER_TYPE,
                        now
                );

        if (updateRows == 1) {
            return Boolean.TRUE;
        }

        /*
         * 影响行数为 0 可能有三种情况：
         * 1. 消息不存在；
         * 2. 消息不属于当前用户；
         * 3. 消息已经是已读状态。
         *
         * 再查询当前用户是否拥有该消息：
         * 拥有则说明已经读过，按幂等语义返回成功；
         * 不拥有则返回统一的不存在提示，避免泄露其他人的消息。
         */
        boolean ownedMessageExists =
                existsOwnedMessage(
                        messageId,
                        userId
                );

        if (ownedMessageExists) {
            return Boolean.TRUE;
        }

        throw new BusinessException(
                ErrorCodeEnum.MESSAGE_NOT_FOUND,
                "消息不存在或无权访问"
        );
    }

    // =========================================================
    // 3. 全部标记已读
    // =========================================================

    /**
     * 将当前用户的全部未读消息标记为已读。
     *
     * 当前没有未读消息时，影响行数为 0，
     * 但最终业务状态已经满足“全部已读”，因此仍返回成功。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean markAllMessagesRead() {

        Long userId = getCurrentAppUserId();

        getEnabledAppUser(userId);

        LocalDateTime now = LocalDateTime.now();

        /*
         * 不需要先查询未读数量。
         *
         * 直接条件更新能够减少一次数据库访问，
         * 并避免查询后到更新前又产生状态变化。
         */
        notifyMessageMapper.markAllRead(
                userId,
                APP_RECEIVER_TYPE,
                now
        );

        return Boolean.TRUE;
    }

    // =========================================================
    // 4. 用户身份校验
    // =========================================================

    /**
     * 获取当前 App 登录用户 ID。
     */
    private Long getCurrentAppUserId() {

        StpKit.APP.checkLogin();

        Object loginId = StpKit.APP.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        try {
            return Long.valueOf(loginId.toString());
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "登录身份不合法"
            );
        }
    }

    /**
     * 查询并校验当前小程序用户。
     */
    private SysUser getEnabledAppUser(Long userId) {

        SysUser user = sysUserMapper.selectById(userId);

        if (user == null
                || isDeleted(user.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND,
                    "用户不存在"
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED,
                    "用户已被禁用"
            );
        }

        return user;
    }

    // =========================================================
    // 5. 消息归属校验
    // =========================================================

    /**
     * 判断指定消息是否属于当前用户。
     *
     * 查询条件必须同时包含：
     * 1. 消息 ID；
     * 2. 当前用户 ID；
     * 3. 小程序用户接收人类型。
     */
    private boolean existsOwnedMessage(
            Long messageId,
            Long userId) {

        LambdaQueryWrapper<NotifyMessage> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                NotifyMessage::getId,
                messageId
        );

        wrapper.eq(
                NotifyMessage::getReceiverId,
                userId
        );

        wrapper.eq(
                NotifyMessage::getReceiverType,
                APP_RECEIVER_TYPE
        );

        return notifyMessageMapper.selectCount(wrapper) > 0;
    }

    // =========================================================
    // 6. 参数校验
    // =========================================================

    /**
     * 规范化分页参数。
     */
    private void normalizePageQuery(
            AppMessagePageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "查询参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    /**
     * 校验消息分页参数。
     */
    private void validatePageQuery(
            AppMessagePageQueryDTO queryDTO) {

        if (queryDTO.getReadStatus() != null
                && !NotifyReadStatusEnum.isValid(
                queryDTO.getReadStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "消息阅读状态不合法"
            );
        }
    }

    /**
     * 校验消息 ID。
     */
    private void validateMessageId(Long messageId) {

        if (messageId == null || messageId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "消息ID不合法"
            );
        }
    }

    // =========================================================
    // 7. VO 转换
    // =========================================================

    /**
     * 将消息实体转换为小程序响应对象。
     */
    private AppMessageVO toAppMessageVO(
            NotifyMessage message) {

        return AppMessageVO.builder()
                .messageId(message.getId())
                .messageType(message.getMessageType())
                .messageTypeText(
                        messageTypeText(
                                message.getMessageType()
                        )
                )
                .messageTitle(message.getMessageTitle())
                .messageContent(message.getMessageContent())
                .bizType(message.getBizType())
                .bizTypeText(
                        bizTypeText(
                                message.getBizType()
                        )
                )
                .bizId(message.getBizId())
                .bizNo(message.getBizNo())
                .readStatus(message.getReadStatus())
                .readStatusText(
                        readStatusText(
                                message.getReadStatus()
                        )
                )
                .readTime(message.getReadTime())
                .createTime(message.getCreateTime())
                .build();
    }

    private String messageTypeText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (NotifyMessageTypeEnum item
                : NotifyMessageTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String bizTypeText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (NotifyBizTypeEnum item
                : NotifyBizTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String readStatusText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (NotifyReadStatusEnum item
                : NotifyReadStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}