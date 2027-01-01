package com.campus.runner.modules.pricing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.pricing.entity.PriceQuote;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * PriceQuoteMapper 中至少需要保留这些 P15 方法。
 * 若当前 Mapper 已有其他方法，请合并，不要直接删除原方法。
 */
@Mapper
public interface PriceQuoteMapper
        extends BaseMapper<PriceQuote> {

    @Select("""
            SELECT *
            FROM price_quote
            WHERE id = #{quoteId}
              AND deleted = 0
            LIMIT 1
            FOR UPDATE
            """)
    PriceQuote selectByIdForUpdate(
            @Param("quoteId") Long quoteId
    );

    @Update("""
            UPDATE price_quote
            SET status = #{targetStatus},
                version = version + 1,
                update_user = #{userId},
                update_time = #{updateTime}
            WHERE id = #{quoteId}
              AND user_id = #{userId}
              AND version = #{version}
              AND status = #{sourceStatus}
              AND used_order_id IS NULL
              AND deleted = 0
            """)
    int invalidateValidByCas(
            @Param("quoteId") Long quoteId,
            @Param("userId") Long userId,
            @Param("version") Integer version,
            @Param("sourceStatus") Integer sourceStatus,
            @Param("targetStatus") Integer targetStatus,
            @Param("updateTime") LocalDateTime updateTime
    );

    @Update("""
            UPDATE price_quote
            SET status = #{usedStatus},
                used_order_id = #{orderId},
                version = version + 1,
                update_user = #{userId},
                update_time = #{updateTime}
            WHERE id = #{quoteId}
              AND user_id = #{userId}
              AND order_draft_id = #{draftId}
              AND version = #{version}
              AND status = #{validStatus}
              AND used_order_id IS NULL
              AND expires_at > #{updateTime}
              AND deleted = 0
            """)
    int markUsedByCas(
            @Param("quoteId") Long quoteId,
            @Param("userId") Long userId,
            @Param("draftId") Long draftId,
            @Param("version") Integer version,
            @Param("validStatus") Integer validStatus,
            @Param("usedStatus") Integer usedStatus,
            @Param("orderId") Long orderId,
            @Param("updateTime") LocalDateTime updateTime
    );
}
