package com.campus.runner.modules.timeout.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.timeout.entity.MqConsumeRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * MQ 消费记录 Mapper。
 */
@Mapper
public interface MqConsumeRecordMapper
        extends BaseMapper<MqConsumeRecord> {

    /**
     * 尝试插入消费记录。
     *
     * 返回 1：第一次消费。
     * 返回 0：该 consumeKey 已存在，说明重复消费。
     */
    @Insert("""
        INSERT IGNORE INTO mq_consume_record
        (
            consumer_group,
            topic,
            tag,
            message_id,
            message_keys,
            consume_key,
            biz_type,
            biz_id,
            biz_no,
            consume_status,
            consume_count,
            first_consume_time,
            last_consume_time,
            success_time,
            fail_reason,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        )
        VALUES
        (
            #{consumerGroup},
            #{topic},
            #{tag},
            #{messageId},
            #{messageKeys},
            #{consumeKey},
            #{bizType},
            #{bizId},
            #{bizNo},
            0,
            1,
            NOW(3),
            NOW(3),
            NULL,
            NULL,
            NOW(3),
            NOW(3),
            0,
            0,
            0
        )
        """)
    int tryInsertProcessing(
            @Param("consumerGroup") String consumerGroup,
            @Param("topic") String topic,
            @Param("tag") String tag,
            @Param("messageId") String messageId,
            @Param("messageKeys") String messageKeys,
            @Param("consumeKey") String consumeKey,
            @Param("bizType") String bizType,
            @Param("bizId") Long bizId,
            @Param("bizNo") String bizNo
    );

    /**
     * 根据 consumeKey 加锁查询。
     */
    @Select("""
        SELECT
            id,
            consumer_group,
            topic,
            tag,
            message_id,
            message_keys,
            consume_key,
            biz_type,
            biz_id,
            biz_no,
            consume_status,
            consume_count,
            first_consume_time,
            last_consume_time,
            success_time,
            fail_reason,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM mq_consume_record
        WHERE consume_key = #{consumeKey}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    MqConsumeRecord selectByConsumeKeyForUpdate(
            @Param("consumeKey") String consumeKey
    );

    /**
     * 标记消费成功。
     */
    @Update("""
        UPDATE mq_consume_record
        SET consume_status = 1,
            success_time = NOW(3),
            last_consume_time = NOW(3),
            update_time = NOW(3),
            fail_reason = NULL
        WHERE consume_key = #{consumeKey}
          AND deleted = 0
        """)
    int markSuccess(
            @Param("consumeKey") String consumeKey
    );

    /**
     * 标记消费失败。
     */
    @Update("""
        UPDATE mq_consume_record
        SET consume_status = 2,
            consume_count = consume_count + 1,
            last_consume_time = NOW(3),
            update_time = NOW(3),
            fail_reason = #{failReason}
        WHERE consume_key = #{consumeKey}
          AND deleted = 0
        """)
    int markFailed(
            @Param("consumeKey") String consumeKey,
            @Param("failReason") String failReason
    );
}