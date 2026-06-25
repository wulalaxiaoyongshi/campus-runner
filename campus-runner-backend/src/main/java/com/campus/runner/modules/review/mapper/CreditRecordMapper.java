package com.campus.runner.modules.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.review.entity.CreditRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 信用流水 Mapper。
 */
@Mapper
public interface CreditRecordMapper extends BaseMapper<CreditRecord> {

    /**
     * 根据幂等键加锁查询信用流水。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            record_no,
            user_id,
            subject_role,
            rule_code,
            change_type,
            change_score,
            before_score,
            after_score,
            biz_type,
            biz_id,
            biz_no,
            idempotent_key,
            request_id,
            reason,
            operator_type,
            operator_id,
            extra_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM credit_record
        WHERE idempotent_key = #{idempotentKey}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    CreditRecord selectByIdempotentKeyForUpdate(
            @Param("idempotentKey") String idempotentKey
    );
}