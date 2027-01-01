package com.campus.runner.modules.ai.mapper;

import com.campus.runner.modules.ai.operations.persistence.OpsAiIdempotentSnapshot;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface OpsAiIdempotentRecordMapper {

    @Insert("""
        INSERT IGNORE INTO idempotent_record
        (
            idempotent_key, biz_type,
            biz_id, biz_no,
            request_hash, response_body,
            process_status, expire_time,
            create_user, update_user, deleted
        )
        VALUES
        (
            #{key}, #{bizType},
            NULL, NULL,
            #{requestHash}, NULL,
            0, #{expireTime},
            #{operatorId}, #{operatorId}, 0
        )
        """)
    int tryInsert(
            @Param("key") String key,
            @Param("bizType") Integer bizType,
            @Param("requestHash") String requestHash,
            @Param("expireTime") LocalDateTime expireTime,
            @Param("operatorId") Long operatorId
    );

    @Select("""
        SELECT id,
               idempotent_key,
               biz_type,
               biz_id,
               biz_no,
               request_hash,
               response_body,
               process_status,
               expire_time
        FROM idempotent_record
        WHERE idempotent_key = #{key}
        LIMIT 1
        FOR UPDATE
        """)
    OpsAiIdempotentSnapshot selectByKeyForUpdate(
            @Param("key") String key
    );

    @Update("""
        UPDATE idempotent_record
        SET biz_id = #{bizId},
            biz_no = #{bizNo},
            update_user = #{operatorId},
            update_time = #{now}
        WHERE idempotent_key = #{key}
          AND process_status = 0
        """)
    int bindBusiness(
            @Param("key") String key,
            @Param("bizId") Long bizId,
            @Param("bizNo") String bizNo,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE idempotent_record
        SET process_status = 1,
            response_body = #{responseBody},
            update_user = #{operatorId},
            update_time = #{now}
        WHERE idempotent_key = #{key}
          AND request_hash = #{requestHash}
          AND process_status = 0
        """)
    int markSuccess(
            @Param("key") String key,
            @Param("requestHash") String requestHash,
            @Param("responseBody") String responseBody,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE idempotent_record
        SET process_status = 2,
            response_body = NULL,
            update_user = #{operatorId},
            update_time = #{now}
        WHERE idempotent_key = #{key}
          AND request_hash = #{requestHash}
          AND process_status = 0
        """)
    int markFailed(
            @Param("key") String key,
            @Param("requestHash") String requestHash,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE idempotent_record
        SET process_status = 0,
            response_body = NULL,
            expire_time = #{expireTime},
            update_user = #{operatorId},
            update_time = #{now}
        WHERE idempotent_key = #{key}
          AND request_hash = #{requestHash}
          AND process_status = 2
        """)
    int resetFailed(
            @Param("key") String key,
            @Param("requestHash") String requestHash,
            @Param("expireTime") LocalDateTime expireTime,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );
}
