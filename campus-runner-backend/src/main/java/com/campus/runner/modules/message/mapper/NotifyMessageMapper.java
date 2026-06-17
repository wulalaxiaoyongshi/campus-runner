package com.campus.runner.modules.message.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.message.entity.NotifyMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 站内消息 Mapper。
 */
@Mapper
public interface NotifyMessageMapper
        extends BaseMapper<NotifyMessage> {

    /**
     * 将当前用户的一条未读消息标记为已读。
     *
     * 安全条件：
     * 1. messageId 必须匹配；
     * 2. receiverId 必须是当前登录用户；
     * 3. receiverType 必须是小程序用户；
     * 4. 只更新未读消息；
     * 5. 逻辑删除的消息不能更新。
     *
     * 为什么增加 read_status = 0：
     * 1. 保证阅读状态只能从未读变成已读；
     * 2. 重复请求不会覆盖第一次的 read_time；
     * 3. 多次并发点击只有一个请求实际完成更新。
     *
     * @return 1 表示本次成功从未读改为已读；
     *         0 表示消息不存在、无权限或已经是已读状态。
     */
    @Update("""
        UPDATE notify_message
        SET read_status = 1,
            read_time = #{readTime},
            update_time = #{readTime},
            update_user = #{userId}
        WHERE id = #{messageId}
          AND receiver_id = #{userId}
          AND receiver_type = #{receiverType}
          AND read_status = 0
          AND deleted = 0
        """)
    int markRead(
            @Param("messageId") Long messageId,
            @Param("userId") Long userId,
            @Param("receiverType") Integer receiverType,
            @Param("readTime") LocalDateTime readTime
    );

    /**
     * 将当前小程序用户的所有未读消息标记为已读。
     *
     * 必须保留 receiver_id 和 receiver_type 条件，
     * 否则可能错误更新其他用户或管理员的消息。
     *
     * 该操作天然幂等：
     * 第一次执行更新未读消息；
     * 后续执行影响行数为 0，但业务结果仍然是成功。
     *
     * @return 本次实际更新的消息数量。
     */
    @Update("""
        UPDATE notify_message
        SET read_status = 1,
            read_time = #{readTime},
            update_time = #{readTime},
            update_user = #{userId}
        WHERE receiver_id = #{userId}
          AND receiver_type = #{receiverType}
          AND read_status = 0
          AND deleted = 0
        """)
    int markAllRead(
            @Param("userId") Long userId,
            @Param("receiverType") Integer receiverType,
            @Param("readTime") LocalDateTime readTime
    );
}