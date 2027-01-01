package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiOrderDraft;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * P15 智能下单草稿 Mapper。
 *
 * 并发原则：
 * 1. 查询归属必须同时带 draftId 和 userId。
 * 2. LLM 调用通过 processing_token CAS 抢占。
 * 3. 报价绑定、确认、过期、删除均通过 version 条件更新。
 * 4. SQL 状态值由 Service 传入，避免与 Java 枚举漂移。
 */
@Mapper
public interface AiOrderDraftMapper
        extends BaseMapper<AiOrderDraft> {

    @Select("""
            SELECT *
            FROM ai_order_draft
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND deleted = 0
            LIMIT 1
            """)
    AiOrderDraft selectOwned(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId
    );

    @Select("""
            SELECT *
            FROM ai_order_draft
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND deleted = 0
            LIMIT 1
            FOR UPDATE
            """)
    AiOrderDraft selectOwnedForUpdate(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId
    );

    @Select("""
            SELECT *
            FROM ai_order_draft
            WHERE id = #{draftId}
              AND user_id = #{userId}
            LIMIT 1
            FOR UPDATE
            """)
    AiOrderDraft selectOwnedIncludingDeletedForUpdate(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId
    );

    /**
     * 抢占 parse 执行权。
     *
     * processing_token 为空，或者旧任务超过恢复时间，才能重新抢占。
     */
    @Update("""
            UPDATE ai_order_draft
            SET processing_token = #{processingToken},
                update_user = #{userId},
                update_time = NOW(3)
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND draft_status = #{parsingStatus}
              AND deleted = 0
              AND (
                    processing_token IS NULL
                    OR update_time < #{recoverBefore}
                  )
            """)
    int claimParseProcessing(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("parsingStatus") String parsingStatus,
            @Param("processingToken") String processingToken,
            @Param("recoverBefore") LocalDateTime recoverBefore
    );

    /**
     * clarify 第一阶段：
     * version + 允许状态 + processing_token CAS。
     *
     * 当旧处理任务超过 recoverBefore 时允许补偿抢占。
     */
    @Update("""
            UPDATE ai_order_draft
            SET processing_token = #{claimToken},
                update_user = #{userId},
                update_time = NOW(3)
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND version = #{version}
              AND draft_status IN (
                    #{needClarificationStatus},
                    #{readyForQuoteStatus},
                    #{quotedStatus}
                  )
              AND deleted = 0
              AND (
                    processing_token IS NULL
                    OR update_time < #{recoverBefore}
                  )
            """)
    int claimClarification(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("version") Long version,
            @Param("needClarificationStatus") String needClarificationStatus,
            @Param("readyForQuoteStatus") String readyForQuoteStatus,
            @Param("quotedStatus") String quotedStatus,
            @Param("claimToken") String claimToken,
            @Param("recoverBefore") LocalDateTime recoverBefore
    );

    /**
     * CLAIM -> RUNNING。
     */
    @Update("""
            UPDATE ai_order_draft
            SET processing_token = #{runningToken},
                update_user = #{userId},
                update_time = NOW(3)
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND processing_token = #{claimToken}
              AND deleted = 0
            """)
    int startClarification(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("claimToken") String claimToken,
            @Param("runningToken") String runningToken
    );

    @Update("""
            UPDATE ai_order_draft
            SET processing_token = NULL,
                update_user = #{userId},
                update_time = NOW(3)
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND processing_token = #{processingToken}
              AND deleted = 0
            """)
    int releaseProcessing(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("processingToken") String processingToken
    );

    /**
     * 把新报价绑定到草稿。
     *
     * 只有 version 和来源状态都没有变化时才能成功。
     */
    @Update("""
            UPDATE ai_order_draft
            SET quote_id = #{quoteId},
                draft_status = #{quotedStatus},
                processing_token = NULL,
                version = version + 1,
                update_user = #{userId},
                update_time = #{updateTime}
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND version = #{version}
              AND draft_status IN (
                    #{readyForQuoteStatus},
                    #{quotedStatus}
                  )
              AND processing_token IS NULL
              AND deleted = 0
            """)
    int bindQuoteByVersion(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("version") Long version,
            @Param("readyForQuoteStatus") String readyForQuoteStatus,
            @Param("quotedStatus") String quotedStatus,
            @Param("quoteId") Long quoteId,
            @Param("updateTime") LocalDateTime updateTime
    );

    /**
     * 草稿过期 CAS。
     */
    @Update("""
            UPDATE ai_order_draft
            SET draft_status = #{expiredStatus},
                processing_token = NULL,
                version = version + 1,
                update_user = #{userId},
                update_time = #{updateTime}
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND version = #{version}
              AND deleted = 0
              AND expires_at IS NOT NULL
              AND expires_at <= #{updateTime}
              AND draft_status NOT IN (
                    #{confirmedStatus},
                    #{expiredStatus}
                  )
            """)
    int expireOwnedByVersion(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("version") Long version,
            @Param("confirmedStatus") String confirmedStatus,
            @Param("expiredStatus") String expiredStatus,
            @Param("updateTime") LocalDateTime updateTime
    );

    /**
     * 确认成功后使用 version、来源状态和 quoteId 做最终 CAS。
     */
    @Update("""
            UPDATE ai_order_draft
            SET draft_status = #{confirmedStatus},
                confirmed_order_id = #{orderId},
                processing_token = NULL,
                version = version + 1,
                update_user = #{userId},
                update_time = #{updateTime}
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND version = #{draftVersion}
              AND draft_status = #{quotedStatus}
              AND quote_id = #{quoteId}
              AND deleted = 0
            """)
    int markConfirmedByVersion(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("draftVersion") Long draftVersion,
            @Param("quotedStatus") String quotedStatus,
            @Param("confirmedStatus") String confirmedStatus,
            @Param("quoteId") Long quoteId,
            @Param("orderId") Long orderId,
            @Param("updateTime") LocalDateTime updateTime
    );

    /**
     * 逻辑删除当前用户草稿。
     *
     * deleted 使用数据库 UNIX_TIMESTAMP()，与项目 MyBatis-Plus
     * Long 类型逻辑删除约定保持一致。
     */
    @Update("""
            UPDATE ai_order_draft
            SET deleted = UNIX_TIMESTAMP(),
                processing_token = NULL,
                version = version + 1,
                update_user = #{userId},
                update_time = #{updateTime}
            WHERE id = #{draftId}
              AND user_id = #{userId}
              AND version = #{version}
              AND deleted = 0
            """)
    int logicalDeleteOwned(
            @Param("draftId") Long draftId,
            @Param("userId") Long userId,
            @Param("version") Long version,
            @Param("updateTime") LocalDateTime updateTime
    );
}
