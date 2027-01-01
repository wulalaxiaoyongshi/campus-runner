package com.campus.runner.modules.idempotent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.idempotent.entity.IdempotentRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface IdempotentRecordMapper
        extends BaseMapper<IdempotentRecord> {

    /**
     * 尝试创建幂等记录。
     *
     * 返回 1：第一次请求，成功占用幂等键。
     * 返回 0：幂等键已经存在。
     */
    @Insert("""
        INSERT IGNORE INTO idempotent_record
        (
            idempotent_key,
            biz_type,
            biz_id,
            biz_no,
            request_hash,
            response_body,
            process_status,
            expire_time,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        )
        VALUES
        (
            #{idempotentKey},
            #{bizType},
            #{bizId},
            #{bizNo},
            #{requestHash},
            NULL,
            0,
            #{expireTime},
            NOW(3),
            NOW(3),
            #{operatorId},
            #{operatorId},
            0
        )
        """)
    int tryInsert(
            @Param("idempotentKey") String idempotentKey,
            @Param("bizType") Integer bizType,
            @Param("bizId") Long bizId,
            @Param("bizNo") String bizNo,
            @Param("requestHash") String requestHash,
            @Param("expireTime") LocalDateTime expireTime,
            @Param("operatorId") Long operatorId
    );

    /**
     * 使用当前读查询幂等记录。
     *
     * 重复请求只校验并回放响应。共享锁定读可见并发提交的记录，
     * 同键读者可以同时持锁，无需将重复键检查取得的 S 锁升级为 X 锁。
     */
    @Select("""
        SELECT
            id,
            idempotent_key,
            biz_type,
            biz_id,
            biz_no,
            request_hash,
            response_body,
            process_status,
            expire_time,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM idempotent_record
        WHERE idempotent_key = #{idempotentKey}
          AND deleted = 0
        LIMIT 1
        FOR SHARE
        """)
    IdempotentRecord selectByKeyForShare(
            @Param("idempotentKey") String idempotentKey
    );

    /**
     * 将幂等请求标记为处理成功，并保存响应结果。
     */
    @Update("""
        UPDATE idempotent_record FORCE INDEX (uk_idempotent_key)
        SET process_status = 1,
            response_body = #{responseBody},
            update_user = #{operatorId},
            update_time = NOW(3)
        WHERE idempotent_key = #{idempotentKey}
          AND process_status = 0
          AND deleted = 0
        """)
    int markSuccess(
            @Param("idempotentKey") String idempotentKey,
            @Param("responseBody") String responseBody,
            @Param("operatorId") Long operatorId
    );
}
